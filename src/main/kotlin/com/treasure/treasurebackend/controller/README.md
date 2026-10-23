# Package `com.treasure.treasurebackend.controller`

## Overview

The `controller` package serves as the primary HTTP API and REST presentation layer for the **Treasure Backend** application. It exposes web endpoints consumed by client applications (such as web frontends and mobile clients) for authentication, user management, game discovery, wishlist tracking, and administrative governance.

All controllers in this package adhere to Spring Web REST architectural conventions:
- Use `@RestController` to expose standard JSON request and response payloads.
- Use `@RequestMapping` to establish clear resource URI namespaces.
- Enforce stateless security and role-based access control via Spring Security annotations (`@PreAuthorize`, `@AuthenticationPrincipal`).
- Leverage Kotlin coroutines (`suspend fun`) for non-blocking asynchronous request processing where external I/O or background pipeline delegation is involved.

---

## Files in this Package

| File | Purpose | Primary Endpoints |
| :--- | :--- | :--- |
| [`AdminController.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/controller/AdminController.kt) | Administrative operations, system diagnostics, background sync triggers, and user moderation. | `/admin/stats`, `/admin/sync/force`, `/admin/users/{userId}/status`, `/admin/users/{userId}/promote`, `/admin/users/{userId}/demote` |
| [`AuthController.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/controller/AuthController.kt) | Identity management, third-party authentication (OAuth2/Google), token refreshes, and session termination. | `/auth/{provider}`, `/auth/refresh`, `/auth/logout` |
| [`GameController.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/controller/GameController.kt) | Game catalog browsing, curated deals, platform-specific deal filtering, search, and deep game data orchestration. | `/games/deals`, `/games/anticipated`, `/games/platforms/{platformId}`, `/games/search`, `/games/{gameId}/details` |
| [`UserController.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/controller/UserController.kt) | Authenticated user self-management, Google Drive cloud integration, account deletion, and media synchronization. | `/users/me/drive/link`, `/users/me`, `/users/me/drive/sync`, `/users/me/drive/sync/status` |
| [`WishlistController.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/controller/WishlistController.kt) | User wishlist lifecycle, item toggling, aggregated wishlist pricing, and detailed wishlist catalog queries. | `/users/wishlist`, `/users/wishlist/{gameId}`, `/users/wishlist/prices`, `/users/wishlist/detailed` |

---

## Detailed Business Logic by Controller

### 1. `AdminController`
* **Package**: `com.treasure.treasurebackend.controller`
* **Base Path**: `/admin`
* **Access Control**: Requires high-privilege authorities (`admin:view_stats`, `admin:trigger_sync`, `admin:ban_user`, `admin:promote_user`).
* **Business Responsibilities**:
  * **Platform Telemetry**: Aggregates macro-level system metrics (total registered users, active sync jobs, synced game count) through `AdminService.getPlatformStatistics()`.
  * **Manual Sync Dispatch**: Triggers an on-demand synchronization job with external providers (ITAD, IGDB, Steam) via `AdminService.triggerManualSync()` and returns a traceable `jobId`.
  * **User Moderation**: Toggles user status between active and `BANNED` states, disallowing banned users from further interaction.
  * **Role Elevation & Demotion**: Manages role transitions between standard users and system administrators.

### 2. `AuthController`
* **Package**: `com.treasure.treasurebackend.controller`
* **Base Path**: `/auth`
* **Access Control**: Public endpoints accessible without an active JWT session.
* **Business Responsibilities**:
  * **Third-Party Login**: Validates federated authentication requests (currently Google ID tokens). Delegates token verification and user provisioning to `AuthService.loginWithGoogle(...)`.
  * **Session Refresh**: Receives an active refresh token and current access token (from the `Authorization` header), validates rotation/expiration, and issues a renewed token pair via `AuthService.refreshSession(...)`.
  * **Session Termination (Logout)**: Extracts the Bearer access token and refresh token, invalidates the refresh token in persistence/Redis, and blacklists the access token via `AuthService.logout(...)`.

### 3. `GameController`
* **Package**: `com.treasure.treasurebackend.controller`
* **Base Path**: `/games`
* **Access Control**: Public catalog access; non-blocking coroutines throughout.
* **Business Responsibilities**:
  * **Deals Aggregation**: Fetches paginated discounts and deals categorized (e.g., `HOT_DEALS`) via `GameService.getItadDealsPaged(...)`.
  * **Anticipated Releases**: Retrieves paginated upcoming games ranked by hype and anticipation metrics via IGDB.
  * **Platform Filtering**: Queries deals filtered by operating system platform ID (e.g., Mac: `2`, Linux: `3`).
  * **Catalog Search**: Performs keyword-based multi-field search across titles.
  * **Master Orchestrator**: Endpoint `/games/{gameId}/details` aggregates and enriches raw game data by combining IGDB metadata, Steam system requirements and pricing, and ITAD deals into a unified `GameEntity`.

### 4. `UserController`
* **Package**: `com.treasure.treasurebackend.controller`
* **Base Path**: `/users`
* **Access Control**: Secured endpoints requiring valid user credentials (`@AuthenticationPrincipal`).
* **Business Responsibilities**:
  * **Google Drive Integration**: Exchanges an authorization server code (`serverAuthCode`) with Google's OAuth2 token endpoint to store persistent offline credentials, enabling user cloud backups.
  * **Account Termination**: Completely deletes the user's account records, active sessions, and revokes credentials from the authentication system.
  * **Asset Sync Queueing**: Enqueues game image synchronization requests into background messaging queues (RabbitMQ) for asynchronous persistence to Google Drive.
  * **Sync Status Inspection**: Provides polling endpoints for clients to monitor cloud sync progress per game ID.

### 5. `WishlistController`
* **Package**: `com.treasure.treasurebackend.controller`
* **Base Path**: `/users/wishlist`
* **Access Control**: Secured endpoints scoped to the authenticated caller's identity.
* **Business Responsibilities**:
  * **Wishlist Retrieval**: Returns list of game IDs saved by the user.
  * **Toggle Wishlist**: Idempotently toggles item membership (adds if not present; removes if already in wishlist).
  * **Wishlist Price Tracking**: Aggregates real-time price drops and current best deals across all items in the user's wishlist.
  * **Detailed Catalog Hydration**: Returns fully populated `GameEntity` structures for the user's saved wishlist items.
