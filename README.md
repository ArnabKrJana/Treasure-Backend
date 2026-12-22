<p align="center">
  <img src="assets/banner.png" alt="Treasure Backend Banner" width="100%">
</p>

<h1 align="center">Treasure Backend</h1>

<p align="center">
  <strong>Backend-for-Frontend powering the Treasure Android ecosystem.</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.3.0-7F52FF?logo=kotlin&logoColor=white">
  <img src="https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white">
  <img src="https://img.shields.io/badge/Spring_Boot-4.0.6-6DB33F?logo=springboot&logoColor=white">
  <img src="https://img.shields.io/badge/PostgreSQL-16+-4169E1?logo=postgresql&logoColor=white">
  <img src="https://img.shields.io/badge/Tests-85_Passing-2EA44F">
  <img src="https://img.shields.io/badge/Coverage-81.2%25_Lines-blue">
  <img src="https://img.shields.io/badge/License-MIT-yellow.svg">
  <a href="https://github.com/ArnabKrJana/Treasure-gamedeals/tags">
    <img src="https://img.shields.io/badge/GitHub-Download_APK-181717?style=for-the-badge&logo=github&logoColor=white">
  </a>
</p>

---

# Overview

Treasure Backend is a **Backend-for-Frontend (BFF)** built with Kotlin and Spring Boot 4 for the **Treasure Android** application.

Instead of letting the mobile client talk directly to multiple external APIs, the backend acts as a unified **API aggregation layer**, combining data from **IsThereAnyDeal (ITAD)**, **IGDB**, and the **Steam Storefront API** into optimized, Paging-friendly responses while handling JWT authentication, Google OAuth2, Redis caching, distributed rate limiting, and asynchronous Google Drive media backups.

---

# Companion Project

| Repository | Description |
| :--- | :--- |
| **Treasure Android** | Jetpack Compose offline-first client consuming this backend ([GitHub](https://github.com/ArnabKrJana/Treasure-gamedeals)) |
| **Treasure Backend** | Spring Boot BFF *(Current Repository)* |

- **Android Repository:** https://github.com/ArnabKrJana/Treasure-gamedeals
- **Latest APK Releases:** https://github.com/ArnabKrJana/Treasure-gamedeals/tags

---

# Core Features

- **Multi-Provider Aggregation:** Unifies ITAD, Steam Storefront, and IGDB into one REST API using Spring declarative `@HttpExchange` clients (`RestClient` + `HttpServiceProxyFactory`).
- **Stateless Auth & Security:** HMAC-SHA JWT access tokens + rotated SHA-256 hashed refresh tokens (`jjwt 0.13.0`), Redis token blacklisting, Google OAuth2 login, and authority-based `@PreAuthorize` RBAC.
- **Caching & Self-Healing Catalog:** PostgreSQL (`JSONB` metadata) + Redis caching, plus automatic wishlist self-healing if referenced games are missing locally.
- **Distributed Rate Limiting:** Token-bucket rate limiting backed by **Bucket4j 8.7.0 + Redis** (`rate_limit:user:{id}` and `rate_limit:ip:{ip}`).
- **Asynchronous Media Pipeline:** **RabbitMQ** quorum queues with exponential retry backoff and Dead Letter Exchange/Queue (`DLX`/`DLQ`) recovery for uploading game artwork to Google Drive.
- **Resilience & Concurrency:** Java 25 Virtual Threads (`spring.threads.virtual.enabled: true`), Kotlin coroutines (`async` parallel enrichment + `Mutex`-protected DB merges), and non-blocking exponential-backoff coroutine retries (`RetryUtils.kt`).
- **Scheduled Synchronization:** 4-tier `GameSyncJob` pipeline (hot/lowest/OS deal pre-warming, daily IGDB anticipated sync, weekly orphan GC, and Redis wishlist price updates).
- **Observability & API Docs:** Spring Boot Actuator (`/actuator/health`, admin-gated `/actuator/metrics`) and interactive Swagger/OpenAPI UI (`springdoc-openapi 3.0.3`).

### Key Backend Workflows

- **Wishlist synchronization:** Direct HTTPS requests between the Android client and backend (no RabbitMQ involved).
- **Game price synchronization:** Scheduled backend tiers pull updated prices from ITAD/IGDB/Steam into PostgreSQL & Redis; Android `WorkManager` fetches updated wishlist prices over HTTP.
- **Wallpaper / Google Drive pipeline:** `/users/me/drive/sync` persists `DriveSyncLog` records and publishes task IDs to RabbitMQ (`drive.sync.exchange`). `DriveSyncListener` downloads artwork and uploads to Google Drive; exhausted failures route to `drive.sync.dlq` and mark the log `FAILED`.

---

# Technology Stack & Verified Versions

All versions below match [`build.gradle.kts`](build.gradle.kts), [`gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties), and [`Dockerfile`](Dockerfile):

| Layer | Technology / Library | Version |
| :--- | :--- | :--- |
| **Language & JVM** | Kotlin (`jvm`, `plugin.spring`, `plugin.jpa`) / Java Toolchain | `2.3.0` / Java `25` (`amazoncorretto:25-alpine`) |
| **Build Tool** | Gradle Wrapper | `9.8.0` (`9.4.1-jdk25` in Docker builder) |
| **Framework** | Spring Boot (`webmvc`, `data-jpa`, `security`, `validation`, `actuator`, `aspectj`) | `4.0.6` |
| **JSON & Coroutines** | Jackson 3 (`tools.jackson.module:jackson-module-kotlin`), `kotlinx-coroutines-core` / `reactor` | Managed by Boot `4.0.6` |
| **Database & Migration** | PostgreSQL JDBC + `spring-boot-starter-flyway` (`flyway-database-postgresql`) | Managed by Boot `4.0.6` |
| **Cache & Messaging** | Spring Data Redis (Lettuce) + Spring AMQP (RabbitMQ) | Managed by Boot `4.0.6` |
| **Rate Limiting** | Bucket4j (`bucket4j-core`, `bucket4j-redis`) | `8.7.0` |
| **Auth & OAuth2** | `io.jsonwebtoken` (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`) + Google API Client | `0.13.0` / `2.9.0` |
| **OpenAPI Docs** | `springdoc-openapi-starter-webmvc-ui` | `3.0.3` |
| **Testing & Coverage** | JUnit 5, MockK, `kotlinx-coroutines-test`, Testcontainers 2, WireMock, JaCoCo, k6 | MockK `1.14.12`, WireMock `3.13.2`, JaCoCo `0.8.14` |

<p align="left">
  <img src="assets/icons/kotlin.png" height="36">
  &nbsp;
  <img src="assets/icons/spring.png" height="36">
  &nbsp;
  <img src="assets/icons/postgres.png" height="36">
  &nbsp;
  <img src="assets/icons/flyway.webp" height="36">
  &nbsp;
  <img src="assets/icons/redis.png" height="36">
  &nbsp;
  <img src="assets/icons/rabbitmq.svg" height="36">
  &nbsp;
  <img src="assets/icons/docker.svg" height="36">
  &nbsp;
  <img src="assets/icons/jwt.svg" height="36">
  &nbsp;
  <img src="assets/icons/google.svg" height="36">
  &nbsp;
  <img src="assets/icons/bucket4j.png" height="36">
  &nbsp;
  <img src="assets/icons/Swagger.svg" height="36">
</p>

---

# Architecture & Preview

<p align="left">
  <a href="https://youtube.com/shorts/XwtVrEoRZl8?feature=share" target="_blank">
    <img src="https://img.youtube.com/vi/XwtVrEoRZl8/hqdefault.jpg" alt="Watch Treasure App Demo Video" width="300" >
  </a>
  <br><br>
  <a href="https://youtube.com/shorts/XwtVrEoRZl8?feature=share" target="_blank">
    <img src="https://img.shields.io/badge/YouTube-Watch%20Demo%20Video-red?style=for-the-badge&logo=youtube&logoColor=white" alt="Watch Demo Video on YouTube">
  </a>
</p>

<br>
<p align="left">
  <img src="assets/screenshots/screenshot_1.png" width="50%"><img src="assets/screenshots/screenshot_2.png" width="50%">
  <img src="assets/screenshots/screenshot_3.png" width="50%">
</p>

```mermaid
flowchart TB

    Android["Treasure Android"]
    Backend["Spring Boot Backend"]
    DB[(PostgreSQL)]
    Cache[(Redis)]
    MQ["RabbitMQ"]
    Worker["Asset Worker"]
    ITAD["ITAD"]
    Steam["Steam"]
    IGDB["IGDB"]
    Drive["Google Drive"]

    Android -->|HTTPS + JWT| Backend

    Backend --> DB
    Backend --> Cache

    Backend -->|Wallpaper job| MQ
    MQ -->|Async asset processing| Worker
    Worker -->|Download wallpaper| Steam
    Worker -->|Upload asset| Drive

    Backend -->|Scheduled & live sync| ITAD
    Backend -->|Enrichment metadata| Steam
    Backend -->|Upcoming & hype data| IGDB

    Android -->|WorkManager price request| Backend
```

---

# Setup & Running Locally

## 1. Prerequisites
- **Option A (Recommended):** Docker Desktop + Docker Compose
- **Option B (Local JVM):** JDK 25, PostgreSQL, Redis, and RabbitMQ

## 2. Environment Variables
Create a `.env` file in the project root (never commit `.env` files — they are ignored by [`.gitignore`](.gitignore)) using the variables defined in [`application.yaml`](src/main/resources/application.yaml) and [`application-prod.yaml`](src/main/resources/application-prod.yaml):

```env
# Spring Profile (local | prod | dev)
SPRING_PROFILES_ACTIVE=local

# Security & JWT
JWT_SECRET_KEY=replace-with-at-least-64-char-random-hex-or-secret
ACCESS_TOKEN_EXPIRATION=900000
REFRESH_TOKEN_EXPIRATION=604800000
SUPER_ADMIN_USER_ID=your-admin-email@example.com

# Third-Party API Credentials
GOOGLE_WEB_CLIENT_ID=your-google-oauth-client-id
GOOGLE_WEB_CLIENT_SECRET=your-google-oauth-client-secret
IGDB_CLIENT_ID=your-twitch-igdb-client-id
IGDB_CLIENT_SECRET=your-twitch-igdb-client-secret
ITAD_API_KEY=your-itad-api-key
```

> **Additional variables when running with `prod` profile (e.g., Render + Upstash + CloudAMQP):**
> - `PORT` (defaults to `8080`)
> - `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`
> - `SPRING_DATA_REDIS_HOST`, `SPRING_DATA_REDIS_PORT`, `SPRING_DATA_REDIS_PASSWORD`, `SPRING_DATA_REDIS_SSL_ENABLED` (`true` for Upstash TLS)
> - `SPRING_RABBITMQ_HOST`, `SPRING_RABBITMQ_PORT`, `SPRING_RABBITMQ_USERNAME`, `SPRING_RABBITMQ_PASSWORD`, `SPRING_RABBITMQ_VIRTUAL_HOST`

## 3. Run via Docker Compose (Full Stack)
The included [`docker-compose.yaml`](docker-compose.yaml) starts PostgreSQL, Redis, RabbitMQ, and the Spring Boot app (`-Xmx350m -Xms150m`, capped at `450M` container RAM) mapped to port `80`:

```bash
docker compose up -d --build
```

Verify the service is healthy:
- Health endpoint: `http://localhost/actuator/health` (or `http://localhost:8080/actuator/health` when running directly)
- Swagger UI: `http://localhost/swagger-ui.html`

## 4. Run Locally with Gradle (`dev` profile)
Ensure local PostgreSQL (`treasure_db` on `localhost:5432`) and Redis (`localhost:6379`) are running, export the API credentials above, and run:

```powershell
# Windows PowerShell
.\gradlew.bat bootRun --args="--spring.profiles.active=dev"
```

```bash
# macOS / Linux
./gradlew bootRun --args="--spring.profiles.active=dev"
```

---

# Testing, Coverage & Performance Benchmarks

This repository includes a **5-layer test and benchmark suite** with detailed, beginner-friendly walkthrough guides for every layer:

| Layer | Focus & Tools | Tests / Scope | Detailed Guide |
| :--- | :--- | :---: | :--- |
| **Layer 1** | **Pure Unit Tests** — JWT crypto, DTO mappers, Steam `[]` JSON deserializer, JPA entity identity, Bearer extraction (no Spring/mocks) | **21 tests** | [`unit/README.md`](src/test/kotlin/com/treasure/treasurebackend/unit/README.md) |
| **Layer 2** | **Service Unit Tests** — MockK + `kotlinx-coroutines-test` covering caching, super-admin lock, wishlist self-healing, token rotation, Drive queueing | **37 tests** | [`service/README.md`](src/test/kotlin/com/treasure/treasurebackend/service/README.md) |
| **Layer 3** | **Web, Security & Rate-Limit Slices** — `@WebMvcTest` + `MockMvc` covering `SecurityConfig`, `JwtAuthenticationFilter`, `@Valid`, `@PreAuthorize`, `RateLimitInterceptor` | **19 tests** | [`web/README.md`](src/test/kotlin/com/treasure/treasurebackend/web/README.md) |
| **Layer 4** | **Real Infrastructure Integration** — Testcontainers (PostgreSQL 16 + Flyway `JSONB`, Redis 7 Bucket4j, RabbitMQ 4 DLQ) + WireMock `503` retry recovery | **8 tests** | [`integration/README.md`](src/test/kotlin/com/treasure/treasurebackend/integration/README.md) |
| **Layer 5** | **Load & Performance Benchmarks** — Grafana `k6` against `450M` / `-Xmx350m` Docker container + WireMock (plus Render smoke check) | **4 k6 suites** | [`perf/README.md`](perf/README.md) |

### Running Automated Tests & JaCoCo Coverage

```powershell
# Fast offline feedback (Layers 1–3, no Docker required)
.\gradlew.bat test --tests "com.treasure.treasurebackend.unit.*" --tests "com.treasure.treasurebackend.service.*" --tests "com.treasure.treasurebackend.web.*" jacocoTestReport

# Full 4-layer suite including Testcontainers + WireMock (requires Docker Desktop)
.\gradlew.bat test jacocoTestReport
```

- **Verified Test Results:** **85 / 85 passing** (`0` failures, `0` errors, `0` skipped)
- **Verified JaCoCo Coverage:** **81.2% overall line coverage** (`1189 / 1465` lines), with **100%** line coverage in `security`, `exception`, `interceptor`, `client/interceptor`, and `config` (report generated at `build/reports/jacoco/test/html/index.html`)
- **Verified `k6` Benchmarks (`450M` RAM / `-Xmx350m` container):**
  - Cut `/games/{id}/details` median latency by **93.8%** (`518.23 ms` miss → `31.98 ms` hit) and `p95` by **89.4%** (`689.91 ms` → `73.13 ms`)
  - Sustained **856.65 req/s** at 40 zero-sleep VUs (`p95 = 89.60 ms`, `0.00%` errors across `25,026` requests)
  - Staged ramp-up (`100 → 300 → 600 → 1000` concurrent VUs, `sleep(1)`) served **33,807** requests with **0.00% failures** (`466.69 req/s` avg throughput, holding `p95` at **6.82 ms** at 300 VUs and **27.47 ms** at 1,000 VUs)
  - Verified Bucket4j + Redis burst limiting (`62` allowed / `38` HTTP `429` blocked on a 100-request burst) and live Render health + Upstash Redis rate limiting (`184.66 ms` warm `p50`)

---

# Project Structure & Package Guides

```text
src/main/kotlin/com/treasure/treasurebackend
├── client/          Declarative @HttpExchange API clients & auth interceptors (Steam, ITAD, IGDB, Drive)
├── config/          Spring Boot infrastructure configs (Redis, RabbitMQ DLQ, Swagger, WebMVC, RateLimit)
├── controller/      REST Controllers
├── dto/             Request & Response DTOs + Jackson 3 custom deserializers
├── entity/          JPA Entities (JSONB mappings & domain enums)
├── exception/       Global @RestControllerAdvice Exception Handler
├── interceptor/     Bucket4j + Redis RateLimitInterceptor
├── job/             4-tier Scheduled Sync & Garbage Collection jobs
├── listener/        RabbitMQ Main & DLQ Consumers
├── repository/      Spring Data JPA Repositories & native cleanup SQL
├── security/        Stateless JWT Filter, JwtService & SecurityConfig
├── service/         Business Logic Interfaces & Implementations (service.impl)
└── util/            Constants, Mappers, HttpUtils & RetryUtils
```

| Package | Architecture Guide | Responsibilities & Design Patterns |
| :--- | :--- | :--- |
| `com.treasure.treasurebackend` | [Root Architecture](src/main/kotlin/com/treasure/treasurebackend/README.md) | Application entry point, Java 25 virtual threads, timezone normalization, and Spring Data `VIA_DTO` support. |
| `controller` | [REST Controllers](src/main/kotlin/com/treasure/treasurebackend/controller/README.md) | OpenAPI/Swagger annotated endpoints for auth, game deals, user wishlists, Drive sync, and admin moderation. |
| `service` | [Business Services](src/main/kotlin/com/treasure/treasurebackend/service/README.md) | Business logic interfaces and implementations (`service.impl`), caching, and parallel catalog aggregation. |
| `security` | [Security Architecture](src/main/kotlin/com/treasure/treasurebackend/security/README.md) | Stateless JWT authentication filter, refresh token rotation, Redis blacklisting, and Spring Security filter chain. |
| `client` | [External API Clients](src/main/kotlin/com/treasure/treasurebackend/client/README.md) | Declarative `@HttpExchange` (`RestClient` + `HttpServiceProxyFactory`) clients for ITAD, IGDB, Steam, Twitch, and Drive. |
| `config` | [Infrastructure Config](src/main/kotlin/com/treasure/treasurebackend/config/README.md) | Configurations for Redis, RabbitMQ (quorum queues/DLQ), Swagger, Drive, Web MVC, and Bucket4j rate limiting. |
| `dto` | [Data Transfer Objects](src/main/kotlin/com/treasure/treasurebackend/dto/README.md) | Validation-annotated request/response payloads and custom Jackson 3 deserializers. |
| `entity` | [Domain Entities](src/main/kotlin/com/treasure/treasurebackend/entity/README.md) | PostgreSQL relational models, native `JSONB` mappings, cascading lifecycles, and domain enums. |
| `repository` | [Persistence Layer](src/main/kotlin/com/treasure/treasurebackend/repository/README.md) | Spring Data JPA repositories, native SQL GC queries, and entity graph N+1 query optimizations. |
| `job` | [Scheduled Tasks](src/main/kotlin/com/treasure/treasurebackend/job/README.md) | 4-tier autonomous background synchronization, deal pre-warming, and database garbage collection. |
| `listener` | [RabbitMQ Consumers](src/main/kotlin/com/treasure/treasurebackend/listener/README.md) | Asynchronous consumers for Google Drive media uploads and Dead Letter Queue (DLQ) recovery. |
| `exception` | [Exception Handling](src/main/kotlin/com/treasure/treasurebackend/exception/README.md) | Centralized `@RestControllerAdvice` handling validation (400), auth (401), access denied (403), and sanitized 500s. |
| `interceptor` | [Traffic Control](src/main/kotlin/com/treasure/treasurebackend/interceptor/README.md) | Distributed token-bucket rate limiting backed by Bucket4j and Redis. |
| `util` | [Utilities & Mappers](src/main/kotlin/com/treasure/treasurebackend/util/README.md) | Upstream-to-entity mappers, cron constants, HTTP header extractors, deal taxonomies, and coroutine `RetryUtils`. |
| `resources` | [Resources & Config](src/main/resources/README.md) | Multi-environment YAML profiles (`dev`, `local`, `prod`, `test`) and Flyway migration schemas. |

---

# License

MIT License.

---

<p align="center">
  Built by Arnab Kumar Jana
</p>
