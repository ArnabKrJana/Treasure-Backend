# Package `com.treasure.treasurebackend` (Root Application Package)

## Overview

`com.treasure.treasurebackend` is the root package of the **Treasure Backend** platform — a high-performance video game deals aggregator, price comparison engine, and cloud media backup system built on **Spring Boot** and **Kotlin**.

The system orchestrates multi-store game deal aggregation (IsThereAnyDeal, Steam, IGDB), provides real-time community price notifications and wishlists, and offloads game asset uploads to user Google Drive folders through distributed message queues.

---

## Architectural Package Map

| Package | Purpose & Documentation Link |
| :--- | :--- |
| `client` | External API clients and authentication interceptors: [`client/README.md`](file:///src/main/kotlin/com/treasure/treasurebackend/client/README.md) |
| `config` | Spring infrastructure configurations (Redis, RabbitMQ, Swagger, Drive, Web MVC, ITAD, IGDB, Steam): [`config/README.md`](file:///src/main/kotlin/com/treasure/treasurebackend/config/README.md) |
| `controller` | REST API endpoints for authentication, games, wishlists, users, and admin operations: [`controller/README.md`](file:///src/main/kotlin/com/treasure/treasurebackend/controller/README.md) |
| `dto` | Strongly-typed request/response data transfer models and custom deserializers: [`dto/README.md`](file:///src/main/kotlin/com/treasure/treasurebackend/dto/README.md) |
| `entity` | Relational domain entities (PostgreSQL JSONB, cascading deletes, enums): [`entity/README.md`](file:///src/main/kotlin/com/treasure/treasurebackend/entity/README.md) |
| `exception` | Centralized `@RestControllerAdvice` error translation and sanitization: [`exception/README.md`](file:///src/main/kotlin/com/treasure/treasurebackend/exception/README.md) |
| `interceptor` | Distributed token-bucket rate limiting via Bucket4j and Redis: [`interceptor/README.md`](file:///src/main/kotlin/com/treasure/treasurebackend/interceptor/README.md) |
| `job` | Tiered background schedulers for deal sync, pre-warming, and database garbage collection: [`job/README.md`](file:///src/main/kotlin/com/treasure/treasurebackend/job/README.md) |
| `listener` | RabbitMQ asynchronous consumers for Google Drive media uploads and DLQ management: [`listener/README.md`](file:///src/main/kotlin/com/treasure/treasurebackend/listener/README.md) |
| `repository` | Spring Data JPA persistence interfaces, custom native SQL, and entity graphs: [`repository/README.md`](file:///src/main/kotlin/com/treasure/treasurebackend/repository/README.md) |
| `security` | Stateless JWT authentication filter, token issuance, and Spring Security configuration: [`security/README.md`](file:///src/main/kotlin/com/treasure/treasurebackend/security/README.md) |
| `service` | Business logic interfaces and implementations (`service` and `service.impl`): [`service/README.md`](file:///src/main/kotlin/com/treasure/treasurebackend/service/README.md) |
| `util` | Domain constants, HTTP extensions, schedulers, and DTO-to-entity mappers: [`util/README.md`](file:///src/main/kotlin/com/treasure/treasurebackend/util/README.md) |

---

## Application Entry Point: `TreasureBackendApplication.kt`

[`TreasureBackendApplication.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/TreasureBackendApplication.kt) serves as the primary bootstrap class:

- **Security Auto-Configuration Exclusion**:
  - `exclude = [UserDetailsServiceAutoConfiguration::class]`: Disables the default auto-generated security user and in-memory password generator, delegating user authentication entirely to custom JWT and OAuth2 filters.
- **Spring Data Web Support**:
  - `pageSerializationMode = VIA_DTO`: Ensures that Spring Data `Page` objects are serialized into standard stable DTO representations rather than internal framework structures.
- **Feature Enablers**:
  - `@EnableScheduling`: Activates Spring's asynchronous task scheduling engine for `GameSyncJob`.
  - `@EnableRetry`: Activates Spring's method-level retry proxies for resilient external API integration.
- **Global Timezone Normalization**:
  - `TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))`: Establishes a uniform JVM system timezone at application launch across all database timestamps and loggers.
