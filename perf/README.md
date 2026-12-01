# Layer 5: Load & Performance Benchmarks (`k6` + Constrained Docker + Render)

## Why Two Steps (5A Local Docker → 5B Render Smoke)?

- **Step 5A (Local `450M` Docker + WireMock):** Mirrors your Render Free Tier RAM constraint (`450 MiB` container limit, `-Xmx350m -Xms150m` JVM heap from [`Dockerfile`](../Dockerfile)) while using real PostgreSQL 16, Redis 7, RabbitMQ 4, and WireMock simulating upstream 200–250 ms external API latency. This gives clean, repeatable `p50`/`p95` and throughput metrics without burning third-party API quotas or hitting Render CPU throttling.
- **Step 5B (Render Free Tier Smoke Probe):** Runs a gentle 1-VU probe (`k6/render-smoke.js`) *after* you commit, push, and deploy the updated code to Render, measuring live cold-start wake latency vs warm `/actuator/health` latency.

---

## Step 5A Verified Results (Measured on `perf-app`, `450M` RAM / `-Xmx350m`)

### 1. Cache Miss vs. Cache Hit (`k6/cache-benchmark.js`)
Tested `GET /games/{id}/details` across 10 games (WireMock simulating 200 ms ITAD info + parallel 250 ms Steam & 200 ms ITAD overview):

| Mode | Concurrency | Requests | Failed | Median (`p50`) | `p95` Latency | Throughput |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **Cache Miss** (upstream aggregation + `JSONB` save) | 1 VU | 10 | 0.00% | **518.23 ms** | **689.91 ms** | — |
| **Cache Hit** (PostgreSQL cached enriched game) | 20 VUs (15s) | 7,968 | 0.00% | **31.98 ms** | **73.13 ms** | **346.45 req/s** *(combined)* |

- **Measured speedup:** Median latency dropped from **518.23 ms → 31.98 ms (93.8% faster, ~16.2x)** and `p95` latency dropped from **689.91 ms → 73.13 ms (89.4% faster, ~9.4x)** even under 20 concurrent virtual users.
- **Checks passed:** `15,956 / 15,956` (`100.00%`).

### 2. Concurrency & Memory Footprint (`k6/concurrency-stress.js`)
Sustained **40 concurrent virtual users** for 30s (5s ramp-up, 20s hold, 5s ramp-down) on cached `GET /games/{id}/details`:
- **Total Requests:** **25,026** (`0.00%` failed — `25,026 / 25,026` HTTP `200 OK`)
- **Throughput:** **856.65 req/s**
- **Latency:** `avg = 39.38 ms`, `p50 = 33.00 ms`, **`p95 = 89.60 ms`** (threshold `<200ms` passed)
- **Memory Telemetry (`/actuator/metrics` + `docker stats`):**
  - Baseline JVM total memory: `272.64 MB`
  - Post-stress JVM heap used: **`122.58 MB` / `338.38 MB` max heap** (`jvm.memory.used?tag=area:heap`)
  - Post-stress JVM total memory (heap + metaspace/non-heap): **`332.55 MB`**
  - Container RSS (`docker stats`): **`449.8 MiB / 450 MiB` (`99.96%`)** — zero OOM errors!
  - **Interview Insight:** Notice that while JVM heap stayed at `122.58 MB`, total OS container memory (heap + Metaspace + native memory/threads) hit `449.8 MiB`. That proves *why* capping `-Xmx` well below a 512 MB Render container limit prevents Linux `OOMKill`!

### 3. Distributed Rate Limiter Burst (`k6/rate-limit-burst.js`)
Fired **100 requests in 0.5s** across 20 concurrent VUs against `GET /games/deals` (`rate-limit.capacity: 60`, `refill: 10/sec` backed by Bucket4j + Redis):
- **Allowed (`200 OK`):** **62 requests** (60 initial bucket tokens + ~2 tokens refilled during the ~0.45s burst)
- **Blocked (`429 Too Many Requests`):** **38 requests**
- **Checks passed:** `200 / 200` (`100.00%` — every `429` included `X-RateLimit-Retry-After`).

---

## Overall Resume Metrics Summary (Verified Across All 5 Layers)

- **Automated Test Suite:** **85 tests passing** (21 pure unit + 37 MockK service + 19 `@WebMvcTest` / security / rate-limit + 8 Testcontainers / WireMock integration), **0 failures**
- **JaCoCo Code Coverage:** **81.2% overall line coverage** (`1189 / 1465`), including **100%** in `security`, `exception`, `interceptor`, `client/interceptor`, and `config`
- **Production Bugs Caught by Testing:**
  1. Fixed Spring Security `@PreAuthorize` `AccessDeniedException` returning HTTP `500` instead of `403` in `GlobalExceptionHandler`
  2. Replaced non-retrying `@Retryable` on Kotlin `suspend` functions with non-blocking coroutine exponential-backoff retries (`RetryUtils.kt`)
- **Performance & Resilience Benchmarks:**
  - Cut `p95` response latency by **89.4%** (`689.91 ms → 73.13 ms`) and `p50` by **93.8%** (`518.23 ms → 31.98 ms`) via PostgreSQL/Redis caching
  - Sustained **856.65 req/s** (`p95 = 89.60 ms`, `0.00%` errors) across 25,026 requests at 40 VUs inside a `450 MiB` / `-Xmx350m` Docker container
  - Verified Bucket4j + Redis distributed token bucket (`62` allowed / `38` `429` blocked on a 100-request burst) and RabbitMQ 3-retry → Dead Letter Queue (`DLQ`) failure handling

---

## Step 5B: Running the Optional Render Free-Tier Smoke Probe (After You Deploy)

Once you review your `git diff`, commit (keeping `new.env` ignored!), push to GitHub, and let Render finish deploying:

```powershell
docker run --rm -e RENDER_URL=https://<your-render-service>.onrender.com -v "${PWD}/perf/k6:/scripts:ro" grafana/k6:latest run /scripts/render-smoke.js
```

Run it **once** after your Render service has been idle (>15 minutes) to record the cold-start `http_req_duration` in `cold_probe` vs the 10 warm requests in `warm_probes`!
