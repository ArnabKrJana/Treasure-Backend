# Package `com.treasure.treasurebackend.config`

## Overview

The `config` package defines Spring infrastructure beans, messaging queues, rate limiting policies, database caching templates, REST client proxy factories, and API documentation components for the **Treasure Backend** application.

---

## Configuration Files Summary

| File | Primary Beans | Description |
| :--- | :--- | :--- |
| [`GlobalConfig.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/config/GlobalConfig.kt) | `Validation` | Configures Jakarta Bean Validation provider beans. |
| [`GoogleDriveConfig.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/config/GoogleDriveConfig.kt) | `RestClient.Builder`, `GoogleDriveApiClient` | Provides reusable REST client builders and builds the Google Drive HTTP service proxy. |
| [`IgdbConfig.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/config/IgdbConfig.kt) | `TwitchAuthClient`, `IgdbApiClient` | Builds declarative HTTP service proxies for Twitch OAuth2 authentication and IGDB game endpoints with attached interceptors. |
| [`ItadConfig.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/config/ItadConfig.kt) | `ItadApiClient` | Builds the IsThereAnyDeal HTTP service proxy with automatic API key injection interceptors. |
| [`RabbitMqConfig.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/config/RabbitMqConfig.kt) | Direct Exchanges, Quorum Queues, Dead Letter Queues, `JacksonJsonMessageConverter` | Declares RabbitMQ messaging topology for Google Drive media sync, featuring Raft-based quorum queues and dead-letter exchange (DLX) retry infrastructure. |
| [`RateLimitConfig.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/config/RateLimitConfig.kt) | `LettuceBasedProxyManager<ByteArray>` | Configures Bucket4j distributed token bucket rate limiting backed by native Lettuce Redis connections. |
| [`RedisConfig.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/config/RedisConfig.kt) | `RedisTemplate<String, Any>` | Configures Redis caching with Kotlin-aware Jackson JSON serializers and String key serializers. |
| [`SteamConfig.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/config/SteamConfig.kt) | `SteamApiClient` | Builds the declarative HTTP service proxy for the Steam Storefront Web API. |
| [`SwaggerConfig.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/config/SwaggerConfig.kt) | `OpenAPI` | Configures OpenAPI 3.0 metadata and JWT Bearer authentication schemes for Swagger UI. |
| [`WebMvcConfig.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/config/WebMvcConfig.kt) | `WebMvcConfigurer` | Registers web request interceptors, binding the distributed rate limiter to heavy search, deal, and authentication endpoints. |

---

## Architectural & Infrastructure Details

### 1. HTTP Service Proxies (`HttpServiceProxyFactory`)
`GoogleDriveConfig`, `IgdbConfig`, `ItadConfig`, and `SteamConfig` utilize Spring declarative HTTP interfaces (`@HttpExchange`). Instead of manually assembling `RestClient` requests or using legacy Feign clients:
- Base URLs default to `Constants` and can be overridden via properties (`itad.base-url`, `steam.base-url`, `twitch.auth-url`, `igdb.base-url`, `google.drive-base-url`) for isolated WireMock integration and benchmark testing.
- Custom request interceptors (`ItadAuthInterceptor`, `IgdbAuthInterceptor`) are attached to enforce API key appending and Bearer token rotation.
- `HttpServiceProxyFactory` generates dynamic Kotlin interface implementations at runtime.

### 2. RabbitMQ Distributed Queue & Dead-Letter Routing (`RabbitMqConfig`)
- **Quorum Queues**: Both main and dead-letter queues (`drive.sync.queue`, `drive.sync.dlq`) utilize durable Raft consensus (`.quorum()`) for high availability and fault tolerance.
- **Dead-Letter Exchange (DLX)**: If message processing fails after configured retry attempts (exponential backoff 2s -> 4s), the broker moves the failed payload to `drive.sync.dlx` via `drive.sync.dlqRoutingKey`.
- **JSON Serialization**: Uses `JacksonJsonMessageConverter` backed by `jacksonObjectMapper()` to transmit payloads as structured JSON rather than native Java serialization.

### 3. Distributed Rate Limiting (`RateLimitConfig` & `WebMvcConfig`)
- Built upon **Bucket4j** and **Lettuce Redis CAS (Compare-And-Swap)** proxy managers.
- Unwraps Spring's `LettuceConnectionFactory` to access the native asynchronous `RedisClient`.
- Configures refill expiration strategies to prevent orphaned Redis keys.
- Applied selectively via `WebMvcConfig` to vulnerable or computationally intensive routes (e.g. search, deals, auth).

### 4. Redis Serialization (`RedisConfig`)
- Key and HashKey: `StringRedisSerializer` (human-readable keys like `blacklist:<token>` or `user:<id>`).
- Value and HashValue: `GenericJacksonJsonRedisSerializer` configured with `jacksonObjectMapper()` to prevent deserialization errors when reconstituting Kotlin data classes.

### 5. Swagger / OpenAPI 3.0 (`SwaggerConfig`)
- Configures security schemes (`BearerAuth`) to allow developers to supply JWT tokens directly in the Swagger UI.
- Defines API documentation titles, descriptions, and semantic versioning.
