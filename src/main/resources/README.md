# Directory `src/main/resources`

## Overview

The `src/main/resources` directory contains application configuration profiles, external service integration settings, database credentials mappings, and Flyway schema migration scripts for the **Treasure Backend** platform.

The configuration architecture leverages Spring Boot multi-profile YAML hierarchies (`application.yaml`, `application-dev.yaml`, `application-local.yml`, `application-prod.yaml`, `application-test.yaml`) to decouple local development, automated testing, and containerized cloud deployment environments.

---

## Directory Inventory & File Roles

| Path | Type | Target Environment | Description |
| :--- | :--- | :--- | :--- |
| [`application.yaml`](file:///src/main/resources/application.yaml) | Base YAML | Global / All Profiles | Core application settings, Project Loom virtual threads, Jackson deserializers, Bucket4j rate limits, JWT expirations, API secret placeholders, and Actuator metrics. |
| [`application-dev.yaml`](file:///src/main/resources/application-dev.yaml) | Profile YAML | Development (`dev`) | Local workstation defaults for PostgreSQL (`treasure_db`) and Redis (`localhost:6379`) with SQL formatting and Hibernate schema validation. |
| [`application-local.yml`](file:///src/main/resources/application-local.yml) | Profile YAML | Local Docker / Compose (`local`) | Environment variable bindings for PostgreSQL, Redis, RabbitMQ, and Flyway migrations with `ddl-auto: update`. |
| [`application-prod.yaml`](file:///src/main/resources/application-prod.yaml) | Profile YAML | Production (`prod`) | Hardened production profile with environment variable secrets, RabbitMQ retry backoff (3 attempts, 2.0x multiplier), SQL logging disabled, and strict Flyway migrations. |
| [`application-test.yaml`](file:///src/main/resources/application-test.yaml) | Profile YAML | Test (`test`) | Legacy H2 placeholder; overridden at test runtime by `src/test/resources/application-test.yaml` + Testcontainers (`PostgreSQL 16`, `Redis 7`, `RabbitMQ 4`) with Flyway and `ddl-auto: validate`. |
| [`db/migration/V1__Initial_Setup.sql`](file:///src/main/resources/db/migration/V1__Initial_Setup.sql) | Flyway SQL | PostgreSQL | Baseline relational schema creating `app_users`, `games`, `game_categories`, `wishlist_items`, `refresh_tokens`, and `drive_sync_logs` tables with native JSONB columns and foreign key cascades. |

---

## Environment Variables & Configuration Properties Reference

The base configuration binds external environment variables with sensible defaults:

| Property Key | Environment Variable | Default Value | Description |
| :--- | :--- | :--- | :--- |
| `jwt.secret-key` | `JWT_SECRET_KEY` | *(Pre-configured 256-bit Hex)* | Cryptographic HMAC-SHA secret used for signing and verifying JSON Web Tokens. |
| `jwt.access-token-expiration` | `ACCESS_TOKEN_EXPIRATION` | `900000` (15 mins) | Lifetime of short-lived JWT access tokens in milliseconds. |
| `jwt.refresh-token-expiration` | `REFRESH_TOKEN_EXPIRATION` | `604800000` (7 days) | Lifetime of persistent session refresh tokens in milliseconds. |
| `google.client-id` | `GOOGLE_WEB_CLIENT_ID` | — | Google Cloud OAuth 2.0 Web Client ID for validating user ID tokens. |
| `google.client-secret` | `GOOGLE_WEB_CLIENT_SECRET` | — | Google Cloud OAuth 2.0 Client Secret for exchanging Drive refresh tokens. |
| `twitch.client-id` | `IGDB_CLIENT_ID` | — | Twitch Developer Client ID for generating IGDB API access tokens. |
| `twitch.client-secret` | `IGDB_CLIENT_SECRET` | — | Twitch Developer Client Secret for App Access Token grant. |
| `itad.api-key` | `ITAD_API_KEY` | — | IsThereAnyDeal API v2 authentication key. |
| `control.super-admin-email` | `SUPER_ADMIN_USER_ID` | — | Email address automatically granted `ADMIN` privileges upon account creation. |
| `spring.datasource.url` | `SPRING_DATASOURCE_URL` | — | JDBC connection URL for PostgreSQL database. |
| `spring.datasource.username` | `SPRING_DATASOURCE_USERNAME` | — | PostgreSQL database username. |
| `spring.datasource.password` | `SPRING_DATASOURCE_PASSWORD` | — | PostgreSQL database password. |
| `spring.data.redis.host` | `SPRING_DATA_REDIS_HOST` | — | Redis server hostname or container alias. |
| `spring.data.redis.port` | `SPRING_DATA_REDIS_PORT` | — | Redis server TCP port (standard: 6379). |
| `spring.rabbitmq.host` | `SPRING_RABBITMQ_HOST` | — | RabbitMQ message broker hostname or cluster endpoint. |
| `spring.rabbitmq.username` | `SPRING_RABBITMQ_USERNAME` | — | RabbitMQ authentication username. |
| `spring.rabbitmq.password` | `SPRING_RABBITMQ_PASSWORD` | — | RabbitMQ authentication password. |

---

## Database Migration Architecture (`V1__Initial_Setup.sql`)

The PostgreSQL relational schema is managed idempotently via **Flyway**:

1. **`app_users`**:
   - Stores user identities with unique constraints on `email` and OAuth `provider_id`.
   - Flags cloud drive connectivity state (`drive_linked`) and stores encrypted Google refresh tokens.
2. **`games`**:
   - Primary game catalog storing pricing, discount cuts, hype metrics, and metadata.
   - Maps semi-structured external fields (`screenshots`, `genres`, `platforms`, `system_requirements`, `other_stores`) to native PostgreSQL `JSONB` columns.
3. **`game_categories`**:
   - Secondary join table storing deal category tags (`HOT_DEALS`, `LOWEST_PRICE`, `SEARCH`, etc.) with `ON DELETE CASCADE` referencing `games.id`.
4. **`wishlist_items`**:
   - Maps user game bookmarks with compound unique constraint `(user_id, game_id)` and foreign key cascade to `app_users`.
5. **`refresh_tokens`**:
   - Multi-device persistent session store indexed by unique hashed `token` strings with foreign key cascade to `app_users`.
6. **`drive_sync_logs`**:
   - Audit trail for background worker media uploads to Google Drive with foreign key cascade to `app_users`.
