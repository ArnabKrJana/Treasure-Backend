# Package `com.treasure.treasurebackend.repository`

## Overview

The `repository` package constitutes the data access layer (DAL) of the **Treasure Backend** system. Built on **Spring Data JPA**, it provides high-performance relational persistence abstractions over PostgreSQL.

This package encapsulates:
- **Spring Data Derived Query Methods**: Automated JPQL generation based on method signatures for efficient filtering, pagination, and existence checks.
- **Entity Graph Query Optimization**: Eliminating `N+1` select performance pitfalls on lazy associations (e.g., eager-joining `User` during `DriveSyncLog` worker processing).
- **Native SQL Ingestion & Maintenance Queries**: High-throughput DDL/DML routines for wiping stale category tags and garbage-collecting orphaned game entities not referenced by active categories or user wishlists.
- **Lightweight Projection & Key Extraction**: Direct extraction of game ID lists for bulk operations without loading full entity graphs into persistence contexts.

---

## Repository Files & Responsibilities

| File | Entity Handled | Key Responsibilities |
| :--- | :--- | :--- |
| [`DriveSyncLogRepository.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/repository/DriveSyncLogRepository.kt) | `DriveSyncLog` | Batch task polling for background Drive upload workers, multi-game sync status queries for client applications, and eager entity graph fetching. |
| [`GameRepository.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/repository/GameRepository.kt) | `GameEntity` | Paginated catalog browsing by dynamic deal category, enrichment verification, bulk category purging prior to sync jobs, and orphan garbage collection. |
| [`RefreshTokenRepository.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/repository/RefreshTokenRepository.kt) | `RefreshToken` | Multi-device session tracking, SHA-256 hashed token lookup, single-device session logout, and administrative cascade revocations. |
| [`UserRepository.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/repository/UserRepository.kt) | `User` | OAuth2 provider identifier queries, email lookups, existence checks, and administrative user metric aggregations (by role and status). |
| [`WishlistItemRepository.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/repository/WishlistItemRepository.kt) | `WishlistItem` | Wishlist item lifecycle, uniqueness checks, selective ID projections, and platform-wide distinct wishlist game ID discovery for targeted enrichment. |

---

## Detailed Business Logic & Data Access Patterns

### 1. `DriveSyncLogRepository`
- **FIFO Queue Processing**:
  - `findTop15ByStatusOrderByCreatedAtAsc(status: SyncStatus)`: Retrieves the oldest pending synchronization tasks in batches of 15. This powers the background worker thread pool to prevent starvation of older requests while throttling concurrent Google Drive API calls.
- **Client Status Polling**:
  - `findByUserIdAndGameIdIn(userId, gameIds)`: Allows client applications (such as mobile or web clients) to query the sync state for a batch of games in a single round-trip.
- **Eager Association Fetching**:
  - `@EntityGraph(attributePaths = ["user"]) fun findWithUserById(id: Long)`: Loads the log entry alongside its parent `User` record in a single SQL `LEFT JOIN`, ensuring access tokens and provider IDs can be evaluated outside an open transaction without encountering `LazyInitializationException`.

### 2. `GameRepository`
- **Category-Based Browsing**:
  - `findByCategoriesContaining(category, pageable)`: Leverages JPA element-collection join traversal to query games associated with specific `DealCategory` values (e.g., `TOP_RATED`, `FREE`, `DEALS`, `UPCOMING`), supporting Spring Data pagination and sorting.
- **Enrichment Check**:
  - `findByIdAndLastEnrichedAtIsNotNull(id)`: Evaluates whether a game has already been augmented with detailed Steam metadata, preventing redundant upstream API calls.
- **Batch Category Invalidation**:
  - `clearCategoriesFromAllGames(categories)`: Executes a direct native SQL `DELETE FROM game_categories WHERE category IN :categories`. Invoked before synchronizing new tiers to remove stale tags in a single transactional database call.
- **Catalog Garbage Collection**:
  - `deleteOrphanedGames()`: Executes native SQL to delete games that are no longer part of any promotional category and are not bookmarked on any user's wishlist:
    ```sql
    DELETE FROM games 
    WHERE id NOT IN (SELECT game_id FROM game_categories) 
      AND id NOT IN (SELECT game_id FROM wishlist_items)
    ```
    This maintains catalog hygiene and bounds storage growth.

### 3. `RefreshTokenRepository`
- **Secure Token Lookup**:
  - `findByToken(token)`: Matches the incoming cryptographically hashed token string against persistent records to validate session continuity during rotation requests.
- **Single Session Logout**:
  - `deleteByToken(token)`: Removes the specific device session token upon user sign-out without terminating other active logins for the same account.
- **Multi-Device Administrative Invalidation**:
  - `deleteByUser(user)`: Instantly purges all active session tokens for a user, effectively terminating all authenticated sessions when a user is banned or suspended.

### 4. `UserRepository`
- **OAuth2 Identity Resolution**:
  - `findByProviderId(providerId)`: Resolves user accounts using the immutable Google OAuth2 subject ID (`sub`).
- **Account Lookup & Validation**:
  - `findByEmail(email)`: Secondary account resolution used as fallback or for account linking.
  - `existsByEmail(email)`: Highly optimized `EXISTS` query that checks account existence without instantiating entity instances in memory.
- **Administrative Metrics**:
  - `countByStatus(status)` and `countByRole(role)`: Provide aggregate user metrics for administrative dashboards.

### 5. `WishlistItemRepository`
- **Wishlist Management**:
  - `findByUser(user)`: Returns all saved games for a user.
  - `findByUserIdAndGameId(userId, gameId)` and `existsByUserAndGameId(user, gameId)`: Guard against duplicate bookmarks and support toggle operations.
  - `deleteByUserAndGameId(user, gameId)`: Removes a specific game from a user's wishlist.
  - `deleteByUser(user)`: Supports complete wishlist clearing.
- **Targeted Synchronization Projections**:
  - `findAllDistinctGameIds()`: Returns a distinct list of all game IDs currently bookmarked across all users in the system. Used by scheduled synchronization jobs to ensure wishlisted titles receive priority pricing updates even if they fall off top promotional deals.
  - `findGameIdsByUserId(userId)`: Fast projection extracting only game ID strings for a specific user.
