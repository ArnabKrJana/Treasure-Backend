# Package `com.treasure.treasurebackend.service` & `service.impl`

## Overview

The `service` package defines the core business logic layer and service interfaces for the **Treasure Backend** application, while the `service.impl` sub-package contains their concrete Spring `@Service` implementations.

This domain layer is responsible for:
- Orchestrating multi-provider game catalog ingestion (IsThereAnyDeal, IGDB, Steam API).
- Managing user authentication lifecycle, Google OAuth2 ID token verification, JWT issuance, and token rotation.
- Mediating Google Drive cloud media synchronization via asynchronous RabbitMQ task queues.
- Synchronizing and self-healing personal user wishlists and price tracking.
- Moderating users, managing administrative RBAC privileges, and computing system-wide telemetry.
- Caching transient OAuth tokens and rate-limited third-party secrets using Redis.

All implementations strictly adhere to:
- **Asynchronous Coroutine Execution**: Non-blocking I/O operations are offloaded to `Dispatchers.IO` via Kotlin coroutines (`suspend fun` and `withContext(Dispatchers.IO)`).
- **Concurrency Protection**: Utilizing coroutine-level `Mutex` (`Mutex.withLock`) to prevent race conditions during high-volume database upserts.
- **Transactional Consistency**: Marking state-mutating persistence flows with Spring `@Transactional`.
- **Fault Tolerance**: Non-blocking coroutine retry (`retryTransient` in `RetryUtils.kt`) with exponential backoff on transient network/DB faults (`RestClientException`, `SocketException`, `DataIntegrityViolationException`) and RabbitMQ dead-letter queue routing.

---

## Service Contracts & Implementations

| Interface (`service`) | Implementation (`service.impl`) | Primary Responsibilities |
| :--- | :--- | :--- |
| [`AdminService.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/service/AdminService.kt) | [`AdminServiceImpl.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/service/impl/AdminServiceImpl.kt) | Platform statistics computation, manual game catalog synchronization, user banning/unbanning with safety locks, and administrator role promotion/demotion. |
| [`AuthService.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/service/AuthService.kt) | [`AuthServiceImpl.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/service/impl/AuthServiceImpl.kt) | Google OAuth2 ID token verification, user auto-provisioning, Super Admin bootstrapping, JWT token pair generation, refresh token rotation, and Google Drive OAuth authorization code exchange. |
| [`DriveSyncService.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/service/DriveSyncService.kt) | [`DriveSyncServiceImpl.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/service/impl/DriveSyncServiceImpl.kt) | Queueing game artwork for cloud upload, RabbitMQ event dispatching, background download-and-upload to Google Drive API, and OAuth revocation handling. |
| [`GameService.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/service/GameService.kt) | [`GameServiceImpl.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/service/impl/GameServiceImpl.kt) | Master game catalog orchestrator: ITAD deals pagination, platform-specific deal filtering, IGDB anticipated games ingestion, keyword search, concurrent parallel enrichment (ITAD + Steam), mutex-protected game merging, and HTML tag sanitization. |
| [`TwitchTokenService.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/service/TwitchTokenService.kt) | [`TwitchTokenServiceImpl.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/service/impl/TwitchTokenServiceImpl.kt) | Manages OAuth2 client-credentials bearer tokens required by Twitch/IGDB API, featuring Redis caching with a safety buffer against expiration. |
| [`WishlistItemService.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/service/WishlistItemService.kt) | [`WishlistItemServiceImpl.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/service/impl/WishlistItemServiceImpl.kt) | Wishlist membership toggling, cached price queries, and automated database self-healing for missing wishlist game entities. |

---

## Detailed Business Logic & Architectural Flows

### 1. `AdminService` / `AdminServiceImpl`
- **Manual Catalog Synchronization**: Executes `GameSyncJob.executeTier1FastSync()` synchronously on an IO thread to immediately ingest and pre-warm current deals without waiting for cron triggers.
- **Platform Telemetry Aggregation**: Queries database repositories to calculate total registered users, banned user count, administrator count, total active wishlists, and indexed games count into a `PlatformStatsDto`.
- **User Moderation & Safety Lock**: 
  - Validates target user existence.
  - Implements **The Safety Lock**: Prohibits banning or demoting the configured Super Admin (`control.super-admin-email`).
  - Sets user status to `BANNED` or `ACTIVE`.
  - Immediately evicts cached user sessions from Redis (`redisTemplate.delete("user:$userId")`) so active JWT filters reject banned users on their very next request.
- **RBAC Role Promotion / Demotion**: Promotes standard users to `Role.ADMIN` and demotes administrators back to `Role.USER`, automatically invalidating user permission caches in Redis.

### 2. `AuthService` / `AuthServiceImpl`
- **Google OAuth2 Authentication**:
  - Uses `GoogleIdTokenVerifier` to cryptographically verify Google ID tokens against Google's public keys for the configured audience (`google.client-id`).
  - Automatically provisions new users or updates existing records.
  - Automatically detects the configured Super Admin email and promotes the account to `Role.ADMIN`.
  - Checks user status; rejects authentication if `UserStatus.BANNED`.
- **JWT Pair Generation & Token Rotation**:
  - Issues short-lived access tokens (HMAC-SHA256) and cryptographically secure random refresh tokens.
  - Hashes refresh tokens before persisting in PostgreSQL to prevent token leakage in database dumps.
  - Enforces single-use refresh token rotation: on refresh, the old token is deleted, the old access token is blacklisted in Redis for its remaining TTL, and a new token pair is issued.
- **Account Deletion & Session Cleanup**:
  - Blacklists the active access token in Redis.
  - Deletes user records in PostgreSQL, triggering cascading deletion of all associated refresh tokens and wishlist items.
- **Google Drive OAuth Linking**:
  - Exchanges a one-time server auth code (`serverAuthCode`) with Google's OAuth2 token endpoint (`https://oauth2.googleapis.com/token`) for a permanent Google Refresh Token.
  - Persists the refresh token to enable headless background uploads to the user's Google Drive.

### 3. `DriveSyncService` / `DriveSyncServiceImpl`
- **Queueing Sync Requests**:
  - Confirms the user has linked their Google Drive account.
  - Persists a `DriveSyncLog` in state `PENDING` for each requested game image.
  - Publishes the log IDs as AMQP messages to RabbitMQ (`RabbitMqConfig.EXCHANGE_NAME`, `RabbitMqConfig.ROUTING_KEY`).
- **Asynchronous Execution & Token Refresh**:
  - Triggered by RabbitMQ consumer listeners.
  - Refreshes Google access tokens on-the-fly using the user's stored Google Refresh Token.
  - Downloads the original game artwork byte payload from external CDNs.
  - Uploads raw image bytes to Google Drive via `GoogleDriveApiClient`.
- **Error Handling & Dead Letter Queuing**:
  - Detects `invalid_grant` errors: if a user revokes app permissions in Google settings, the service wipes the dead token, unlinks Drive, and marks the task as `FAILED` with `AUTH_REVOKED`.
  - For transient network failures, rethrows the exception to activate Spring AMQP retry policies (2s -> 4s exponential backoff -> Dead Letter Queue).

### 4. `GameService` / `GameServiceImpl`
- **ITAD Deals Pagination**:
  - Ingests deals from IsThereAnyDeal API sorted by discount cut or hotness score.
  - Maps external DTOs to internal `GameEntity` representations.
  - Employs pagination simulation to keep `last: false` on active pages to support seamless infinite scrolling on client apps.
- **Platform-Specific Filtering**:
  - Over-fetches deal batches (4x batch size) and filters deals in-memory by platform compatibility (e.g. Mac: `2`, Linux: `3`) before saving.
- **IGDB Anticipated Releases**:
  - Constructs IGDB Apicalypse queries targeting unreleased games (`first_release_date > now & game_type = 0 & platforms = (6)`).
  - Caches total counts in Redis for 12 hours to minimize unnecessary API quota consumption.
- **Master Game Orchestrator (`getEnrichedGameDetails`)**:
  - Strict cache validation: checks if enriched fields (e.g. description) are already present and fresh.
  - Concurrently queries Steam Storefront API and IsThereAnyDeal Price Overview in parallel using coroutine `async`/`await`.
  - Parses minimum and recommended system requirements from Steam HTML payloads into structured `SystemRequirement` entities.
  - Consolidates alternative store deals into `StoreDeal` records and records `lastEnrichedAt`.
- **Concurrency-Safe Upsert (`mergeAndSaveGames`)**:
  - Protected by a coroutine `Mutex` (`saveMutex.withLock`) to prevent concurrent transactions from creating duplicate game rows or overwriting enriched metadata with placeholder data.
- **HTML Sanitization (`cleanSteamHtml`)**:
  - Strips HTML tags and decodes common HTML entities (`&quot;`, `&amp;`, `&lt;`, `&gt;`) from external store descriptions.

### 5. `TwitchTokenService` / `TwitchTokenServiceImpl`
- **Client Credentials OAuth2 Token Management**:
  - Queries Redis RAM (`Constants.REDIS_TWITCH_TOKEN_KEY`) for cached Twitch/IGDB application bearer tokens.
  - On cache miss, requests a new token from Twitch OAuth2 endpoint using configured `twitch.client-id` and `twitch.client-secret`.
  - Caches the token with a 1-hour safety buffer subtracted from `expires_in` to eliminate edge-case token expiration mid-request.

### 6. `WishlistItemService` / `WishlistItemServiceImpl`
- **Wishlist Toggle**:
  - Checks if a game is already wishlisted by the user. If present, removes it; if absent, uses JPA proxy references (`userRepository.getReferenceById`) for lightweight association and persistence.
- **Wishlist Price Aggregation**:
  - Fetches wishlisted game IDs for the user and retrieves cached real-time price payloads directly from Redis (`wishlist:price:{gameId}`).
- **Self-Healing Database Pattern**:
  - When fetching detailed wishlists, detects "ghost" records (game IDs present in the wishlist table but missing from the primary `games` table).
  - Automatically synthesizes placeholder entities and invokes `gameService.mergeAndSaveGames(...)` to self-heal catalog consistency before returning the complete list to clients.
