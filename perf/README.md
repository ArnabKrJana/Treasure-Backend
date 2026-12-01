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

### 3. Staged Ramp-Up Up to 1,000 Concurrent Users (`k6/staged-ramp.js`)
Ramped traffic smoothly across **4 steady stages (`100 → 300 → 600 → 1000` concurrent VUs)** with `sleep(1)` mobile think time over 73s inside the `450 MiB` / `-Xmx350m` container (`HIKARI_MAX = 10`, Java 25 Virtual Threads enabled):

| Stage | Target VUs | `avg` | Median (`p50`) | `p95` Latency | `max` |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **Stage 1** *(JVM JIT + pool warm-up)* | 100 VUs | 11.52 ms | **7.42 ms** | **24.35 ms** | 181.42 ms |
| **Stage 2** *(warmed HotSpot JIT)* | 300 VUs | 4.75 ms | **4.57 ms** | **6.82 ms** | 23.54 ms |
| **Stage 3** | 600 VUs | 4.93 ms | **4.19 ms** | **9.95 ms** | 29.67 ms |
| **Stage 4** *(peak 1,000 VUs)* | 1,000 VUs | 9.07 ms | **5.21 ms** | **27.47 ms** | 139.20 ms |

- **Total Requests:** **33,807** (**100.00% HTTP `200 OK`**, `0.00%` failures)
- **Overall Throughput:** **466.69 req/s** overall (`med = 5.17 ms`, `avg = 19.32 ms`, overall `p95 = 72.52 ms` including ramp transitions)
- **Post-Ramp Memory & Pool State:** `160.47 MB` JVM heap used, `433.3 MiB / 450 MiB` (`96.28%`) container RSS, `HIKARI_MAX = 10`
- **Key Engineering Insight:** Stage 1 (`100` VUs) showed higher tail latency (`24.35 ms` p95 / `181.42 ms` max) during initial JVM JIT & connection warm-up, dropped to **`6.82 ms` p95** at 300 VUs once warm, and stayed at **`27.47 ms` p95** even at **1,000 concurrent VUs** thanks to Java 25 Virtual Threads and fast cached `JSONB` / Redis lookups.

### 4. Distributed Rate Limiter Burst (`k6/rate-limit-burst.js`)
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
  - Staged k6 ramp-up (`100 → 300 → 600 → 1000` concurrent VUs with `sleep(1)`): served **33,807 requests** at **466.69 req/s** with **0.00% errors** (`p95 = 24.35 ms` @ 100 VUs, `6.82 ms` @ 300 VUs, `9.95 ms` @ 600 VUs, **`27.47 ms` @ 1000 VUs**; post-ramp heap `160.47 MB`, container RSS `433.3 MiB / 450 MiB`)
  - Cut `p95` response latency by **89.4%** (`689.91 ms → 73.13 ms`) and `p50` by **93.8%** (`518.23 ms → 31.98 ms`) via PostgreSQL/Redis caching
  - Sustained **856.65 req/s** (`p95 = 89.60 ms`, `0.00%` errors) across 25,026 requests at 40 VUs inside a `450 MiB` / `-Xmx350m` Docker container
  - Verified Bucket4j + Redis distributed token bucket (`62` allowed / `38` `429` blocked on a 100-request burst) and RabbitMQ 3-retry → Dead Letter Queue (`DLQ`) failure handling
  - Live Render free-tier smoke check (`GET /actuator/health`): **11/11 HTTP `200 UP`**, `2334.14 ms` initial TLS/connection warmup vs. **`184.66 ms` warm `p50`** / **`262.42 ms` warm `p95`**

---

## Step 5B: Live Render Free-Tier Smoke Probe Results (`https://treasure-backend-i2qf.onrender.com`)

Executed sequentially (`1` initial connection probe + `10` warm probes with 500 ms interval, plus 3 live endpoint checks) against the deployed Render Free Tier instance:

- **`GET /actuator/health` (`11 / 11` HTTP `200`, `{"groups":["liveness","readiness"],"status":"UP"}`):**
  - Initial request (`iter=0`, recently deployed instance / TLS + connection setup): **`2334.14 ms`** (`2.33 s`)
  - Warm requests (`iter=1..10`): `min = 172.15 ms`, **`p50 = 184.66 ms`**, `avg = 197.90 ms`, **`p95 / max = 262.42 ms`**
- **Live Security, Upstash Redis Rate Limiting & OpenAPI Checks:**
  - `POST /auth/github` → `401 Unauthorized` (`{"error":"Unsupported provider: github"}`) with **`X-RateLimit-Remaining: 59`** (verifies live Upstash Redis TLS + Bucket4j token decrement)
  - `GET /admin/stats` (unauthenticated) → `401 Unauthorized`
  - `GET /v3/api-docs` → `200 OK` (`11,417` bytes)

> **Note:** To capture a full Render Free Tier spin-down cold start (`>15 min` idle), wait at least 15 minutes with zero traffic and run [`render-smoke.js`](k6/render-smoke.js) (requires Docker Desktop running for `grafana/k6`):

```powershell
docker run --rm -e RENDER_URL=https://treasure-backend-i2qf.onrender.com -v "${PWD}/perf/k6:/scripts:ro" grafana/k6:latest run /scripts/render-smoke.js
```
