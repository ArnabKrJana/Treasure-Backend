# Layer 4: Real Infrastructure Integration Tests (`com.treasure.treasurebackend.integration`)

## What Are Testcontainers & WireMock? (Simple Interview Words)

Think of your backend as having **two kinds of neighbors**:
1. **Neighbors you own** (PostgreSQL, Redis, RabbitMQ)
2. **Neighbors on the internet** (IsThereAnyDeal, Steam, IGDB, Twitch)

### 1. Testcontainers = "Disposable Real Databases in Docker"
- **Simple words:** Instead of faking PostgreSQL with H2 (which breaks on `JSONB` columns and native PostgreSQL `DELETE` SQL), **Testcontainers** automatically starts **real PostgreSQL, real Redis, and real RabbitMQ inside temporary Docker containers** when tests start, runs your real Flyway migrations (`V1__Initial_Setup.sql`), runs your tests, and cleans up the containers when done.
- **How to explain it in an interview:**
  > *"We replaced H2 with Testcontainers running real PostgreSQL 16, Redis 7, and RabbitMQ 4 containers via `@DynamicPropertySource`, so our Flyway migrations, Hibernate `JSONB` mappings, Bucket4j Redis rate limiting, and RabbitMQ Dead Letter Queue routing are tested against the exact engines we run in production."*

### 2. WireMock = "A Fake Internet Server You Control"
- **Simple words:** You can’t tell real Steam or IsThereAnyDeal servers *"Hey, please fail with HTTP 503 twice and then succeed on the 3rd try!"* — and hitting live APIs in tests is slow, flaky, and burns API rate limits. **WireMock** starts a tiny local HTTP server during tests that pretends to be ITAD, Steam, Twitch, and IGDB. You tell it exactly what JSON, headers, delays, or error codes (`503`, `429`) to return, and verify that your backend sent the right query params and headers.
- **How to explain it in an interview:**
  > *"We used WireMock to simulate upstream ITAD, Steam, and IGDB HTTP responses—including deterministic `503` failure scenarios—so we could verify our auth interceptors, Jackson deserialization, and exponential-backoff retry behavior offline and reproducibly."*

---

## Real Production Bug #2 Caught by Layer 4!

While writing `WireMockRetryAndApiIntegrationTest`, we configured WireMock to return **HTTP `503` twice, then `200 OK`** to test `@Retryable` in [`GameServiceImpl.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/service/impl/GameServiceImpl.kt).

**What happened?** Attempt #1 threw `503` immediately—**Spring Retry didn't retry at all!**

**Why?**
- `getItadDealsPaged`, `getPlatformSpecificDealsPaged`, and `getIgdbAnticipatedPaged` are Kotlin **`suspend fun`** methods.
- Spring Retry's `@Retryable` uses synchronous Spring AOP proxies, which do **not** wrap and replay Kotlin `suspend` continuations properly when they fail.
- **The Fix:** Replaced `@Retryable` on those `suspend` methods with a non-blocking coroutine retry utility [`RetryUtils.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/util/RetryUtils.kt) (`retryTransient` using `kotlinx.coroutines.delay` with exponential backoff and structured-concurrency `CancellationException` preservation).
- **Result:** WireMock verified all **3 attempts** executed, `ItadAuthInterceptor` preserved `shops=61,35,16` + `?key=...`, and the game saved cleanly to PostgreSQL!

---

## How to Run the Entire 4-Layer Test Suite

Make sure **Docker Desktop** is running, then run:

```powershell
.\gradlew.bat test jacocoTestReport
```

---

## Measured Coverage Progress (Full 4-Layer Suite)

- **Total tests passing:** **85 / 85** (0 failures, 0 errors, 0 skipped)
- **Overall Line Coverage:** `59.3%` → `71.5%` → **81.2%** (`1189 / 1465` lines)
- **Overall Instruction Coverage:** **76.4%** (`6590 / 8631` instructions)
- **100% Line-Covered Packages:** `security` (`93/93`), `exception` (`19/19`), `interceptor` (`26/26`), `client/interceptor` (`18/18`), `config` (`102/102`), `entity/enums` (`18/18`)
- **Other Key Packages:** `entity` (`97.9%`), `util` (`94.6%`), `service/impl` (`77.8%`), `listener` (`72.7%`)

---

## Summary of What Layer 4 Tests (5 Files, 8 Integration Tests)

| Test File | Real Infrastructure Used | Tests | What It Proves |
| :--- | :--- | :---: | :--- |
| [`BaseIntegrationTest.kt`](BaseIntegrationTest.kt) | Postgres 16 + Redis 7 + RabbitMQ 4 + WireMock | — | Singleton containers shared across tests (`1` Spring context) for fast, isolated execution. |
| [`PostgresAndFlywayIntegrationTest.kt`](PostgresAndFlywayIntegrationTest.kt) | Real PostgreSQL + Flyway | 2 | `V1__Initial_Setup.sql` + `ddl-auto: validate` pass; `JSONB` columns serialize/deserialize; native SQL `deleteOrphanedGames()` deletes unreferenced games while preserving wishlisted ones. |
| [`RedisRateLimiterIntegrationTest.kt`](RedisRateLimiterIntegrationTest.kt) | Real Redis + Bucket4j | 1 | Full HTTP request → `RateLimitInterceptor` → Redis CAS decrements `X-RateLimit-Remaining` (`4..0`) and enforces **429 Too Many Requests** + `X-RateLimit-Retry-After` on request #6. |
| [`WireMockRetryAndApiIntegrationTest.kt`](WireMockRetryAndApiIntegrationTest.kt) | WireMock + Postgres + Redis | 3 | Coroutine retry recovers after 2x `503`s; parallel ITAD+Steam enrichment persists `JSONB`; IGDB pipeline caches Twitch token (`Client-ID` + `Bearer`) in Redis. |
| [`RabbitMqDlqIntegrationTest.kt`](RabbitMqDlqIntegrationTest.kt) | Real RabbitMQ 4 + Postgres | 1 | Failed `DriveSyncLog` message exhausts 3 RabbitMQ retries (`200ms → 400ms`), routes via `DLX_EXCHANGE` to `DLQ_QUEUE`, and `DriveSyncListener` marks status `FAILED` in Postgres. |
| [`TreasureBackendApplicationTests.kt`](../TreasureBackendApplicationTests.kt) | Full Context | 1 | Full Spring Boot 4 application context boots cleanly end-to-end. |
