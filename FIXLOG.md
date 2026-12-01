# Fix Log & Testing Audit Record — Treasure Backend

This log records the real production bugs, configuration gaps, and documentation mismatches uncovered and resolved while building the 5-layer test and benchmark suite.

---

## 1. Production Bugs Caught & Fixed

### Fix #1 — `@PreAuthorize` Authorization Failures Returned HTTP `500` Instead of `403 Forbidden`
- **Discovered In:** Layer 3 ([`SecurityAndJwtFilterWebTest.kt`](src/test/kotlin/com/treasure/treasurebackend/web/SecurityAndJwtFilterWebTest.kt))
- **Symptom:** Calling `GET /admin/stats` (annotated with `@PreAuthorize("hasAuthority('admin:view_stats')")`) using a valid `Role.USER` JWT returned **HTTP `500 Internal Server Error`** instead of **`403 Forbidden`**.
- **Root Cause:** Spring Security throws `AuthorizationDeniedException` (a subclass of `org.springframework.security.access.AccessDeniedException`) inside the controller proxy. [`GlobalExceptionHandler.kt`](src/main/kotlin/com/treasure/treasurebackend/exception/GlobalExceptionHandler.kt) defined a catch-all `@ExceptionHandler(Exception::class)` without handling `AccessDeniedException`, swallowing the authorization denial before Spring Security could translate it to HTTP `403`.
- **Fix Applied:** Added `@ExceptionHandler(AccessDeniedException::class)` in [`GlobalExceptionHandler.kt`](src/main/kotlin/com/treasure/treasurebackend/exception/GlobalExceptionHandler.kt) returning `403 Forbidden` with `{"error": "Access denied"}`.
- **Verification:** `SecurityAndJwtFilterWebTest` asserts `403 Forbidden` + `$.error == "Access denied"` for `Role.USER`, and `200 OK` for `Role.ADMIN`.

---

### Fix #2 — `@Retryable` Performed Zero Retries on Kotlin `suspend` Functions
- **Discovered In:** Layer 4 ([`WireMockRetryAndApiIntegrationTest.kt`](src/test/kotlin/com/treasure/treasurebackend/integration/WireMockRetryAndApiIntegrationTest.kt))
- **Symptom:** When WireMock injected HTTP `503 Service Unavailable` responses on `/deals/v2`, `GameServiceImpl.getItadDealsPaged` failed immediately on attempt #1 without retrying.
- **Root Cause:** `getItadDealsPaged`, `getPlatformSpecificDealsPaged`, and `getIgdbAnticipatedPaged` in [`GameServiceImpl.kt`](src/main/kotlin/com/treasure/treasurebackend/service/impl/GameServiceImpl.kt) are Kotlin **`suspend fun`** methods. Spring Retry's `@Retryable` AOP proxy does not intercept and replay Kotlin `suspend` continuations when failures occur.
- **Fix Applied:**
  - Created non-blocking coroutine retry helper `retryTransient(...)` in [`RetryUtils.kt`](src/main/kotlin/com/treasure/treasurebackend/util/RetryUtils.kt) using `kotlinx.coroutines.delay`, exponential backoff (`multiplier = 2.0`, configurable `app.retry.initial-delay-ms` defaulting to `2000L`), and `CancellationException` preservation.
  - Replaced `@Retryable` on the three `suspend` methods in [`GameServiceImpl.kt`](src/main/kotlin/com/treasure/treasurebackend/service/impl/GameServiceImpl.kt) with `retryTransient` matching `RestClientException`, `SocketException`, and `DataIntegrityViolationException`.
  - Removed unused `@EnableRetry` from [`TreasureBackendApplication.kt`](src/main/kotlin/com/treasure/treasurebackend/TreasureBackendApplication.kt).
- **Verification:** `WireMockRetryAndApiIntegrationTest` proved 3 WireMock attempts (2x `503` → `200 OK`) succeeded and persisted the deal in PostgreSQL.

---

## 2. Testability, Infrastructure & Security Hygiene Fixes

### Fix #3 — Broken H2 Test Profile Replaced by Real Testcontainers (`PostgreSQL 16`, `Redis 7`, `RabbitMQ 4`)
- **Problem:** `src/main/resources/application-test.yaml` configured an H2 datasource (`org.h2.Driver`), even though `h2` was absent from [`build.gradle.kts`](build.gradle.kts), [`GameEntity.kt`](src/main/kotlin/com/treasure/treasurebackend/entity/GameEntity.kt) uses PostgreSQL `JSONB` columns, [`V1__Initial_Setup.sql`](src/main/resources/db/migration/V1__Initial_Setup.sql) uses `BIGSERIAL` + `JSONB`, and [`GameRepository.kt`](src/main/kotlin/com/treasure/treasurebackend/repository/GameRepository.kt) uses native PostgreSQL `DELETE` SQL. Additionally, [`TreasureBackendApplicationTests.kt`](src/test/kotlin/com/treasure/treasurebackend/TreasureBackendApplicationTests.kt) failed without running external infrastructure and env vars.
- **Fix Applied:**
  - Added [`src/test/resources/application-test.yaml`](src/test/resources/application-test.yaml) with Flyway + `ddl-auto: validate`, test property stubs, fast RabbitMQ retry config, and added `!src/test/resources/application-test.yaml` in [`.gitignore`](.gitignore).
  - Created [`BaseIntegrationTest.kt`](src/test/kotlin/com/treasure/treasurebackend/integration/BaseIntegrationTest.kt) with singleton `postgres:16-alpine`, `redis:7-alpine`, `rabbitmq:4.0-alpine`, and WireMock (`3.13.2`), wired via `@DynamicPropertySource`, and updated [`TreasureBackendApplicationTests.kt`](src/test/kotlin/com/treasure/treasurebackend/TreasureBackendApplicationTests.kt) to extend it.

### Fix #4 — External API Base URL Parameterization for Isolated Integration & Load Testing
- **Problem:** [`ItadConfig.kt`](src/main/kotlin/com/treasure/treasurebackend/config/ItadConfig.kt), [`SteamConfig.kt`](src/main/kotlin/com/treasure/treasurebackend/config/SteamConfig.kt), [`IgdbConfig.kt`](src/main/kotlin/com/treasure/treasurebackend/config/IgdbConfig.kt), and [`GoogleDriveConfig.kt`](src/main/kotlin/com/treasure/treasurebackend/config/GoogleDriveConfig.kt) hardcoded `Constants.*` URLs, making end-to-end WireMock fault injection and isolated `k6` load testing impossible without hitting live external services.
- **Fix Applied:** Injected `@Value` properties (`itad.base-url`, `steam.base-url`, `twitch.auth-url`, `igdb.base-url`, `google.drive-base-url`) defaulting to the exact `Constants.*` production URLs.

### Fix #5 — Secret Protection in Git Index (`new.env`)
- **Problem:** `new.env` was staged in the Git index (`AM new.env`) despite `*.env` in [`.gitignore`](.gitignore).
- **Fix Applied:** Unstaged via `git reset HEAD -- new.env` so `new.env` stays on disk and remains ignored by Git.

---

## 3. Documentation & Version Corrections
- Updated root [`README.md`](README.md) with verified [`build.gradle.kts`](build.gradle.kts) versions (`Spring Boot 4.0.6` instead of `4.1.0`, `Kotlin 2.3.0`, `Java 25`, `Gradle 9.8.0`, `jjwt 0.13.0`, `Bucket4j 8.7.0`, `springdoc-openapi 3.0.3`, `google-api-client 2.9.0`), replaced `WebClient / RestTemplate` with `@HttpExchange` (`RestClient`), added full local & Docker setup instructions, and linked all 5 testing/benchmark guides.
- Synchronized package `README.md` guides in `treasurebackend/`, `service/`, `exception/`, `util/`, `config/`, `security/`, `resources/`, and `test/.../service/`.

---

## 4. Verification Snapshot (All 5 Layers)
- **Automated Test Suite (`.\gradlew.bat test jacocoTestReport`):** **85 / 85 passing** (`0` failures, `0` errors, `0` skipped)
- **JaCoCo Line Coverage:** **81.2%** overall (`1189 / 1465`), **100%** across `security`, `exception`, `interceptor`, `client/interceptor`, and `config`
- **k6 Docker Benchmarks (`450M` RAM / `-Xmx350m`):**
  - Cache Miss vs Hit (`/games/{id}/details`): `p50` `518.23 ms → 31.98 ms` (`-93.8%`), `p95` `689.91 ms → 73.13 ms` (`-89.4%`)
  - 40-VU Concurrency Stress: `25,026` requests, `856.65 req/s`, `p95 = 89.60 ms`, `0.00%` failures (`122.58 MB` heap used / `449.8 MiB` RSS)
  - Staged Ramp-Up (`100 → 300 → 600 → 1000` VUs, `sleep(1)`): `33,807` requests, `0.00%` failures, `466.69 req/s` overall (`p95`: `24.35 ms` @100 VUs → `6.82 ms` @300 VUs → `9.95 ms` @600 VUs → `27.47 ms` @1,000 VUs; `160.47 MB` heap / `433.3 MiB` RSS)
  - Bucket4j + Redis Rate-Limit Burst (100 reqs in 0.5s): `62` allowed (`200`), `38` blocked (`429` + `X-RateLimit-Retry-After`)
- **Live Render Free-Tier Smoke Verification (`https://treasure-backend-i2qf.onrender.com`):**
  - `GET /actuator/health` (`11 / 11` `200 UP`): initial `2334.14 ms`, warm `p50 = 184.66 ms` / `p95 = 262.42 ms`
  - `POST /auth/github` returned `401` with `X-RateLimit-Remaining: 59` (live Upstash Redis Bucket4j verified); `GET /admin/stats` (unauthenticated) returned `401`; `GET /v3/api-docs` returned `200` (`11,417` bytes)
