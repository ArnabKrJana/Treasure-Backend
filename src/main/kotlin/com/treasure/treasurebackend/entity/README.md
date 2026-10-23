# Package `com.treasure.treasurebackend.entity` & `entity.enums`

## Overview

The `entity` package and its sub-package `entity.enums` define the core JPA domain models, relational mappings, PostgreSQL JSONB structures, and enumerated domain types for the **Treasure Backend** platform.

These entities model the persistence domain:
- **Relational Integrity**: Managing foreign key relationships between users, multi-device refresh tokens, wishlists, and cloud sync logs.
- **Cascading Lifecycles**: Configuring `CascadeType.ALL` and `orphanRemoval = true` on the `User` root entity to guarantee that account deletion cleanly wipes out child records without leaving dangling foreign references.
- **PostgreSQL JSONB Optimization**: Persisting semi-structured and variable third-party payload elements (screenshots, genres, system hardware specs, and external store prices) as high-performance JSONB columns via `@JdbcTypeCode(SqlTypes.JSON)`.
- **Hibernate Proxy & Lazy Loading Safety**: Custom `equals`, `hashCode`, and `toString` implementations designed to prevent `LazyInitializationException` and handle Hibernate dynamic proxies safely.

---

## Entities & Enums Summary

| File | Type | Table Name | Description |
| :--- | :--- | :--- | :--- |
| [`Users.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/entity/Users.kt) | Entity (`User`) | `app_users` | Root user account entity holding credentials, profile attributes, Google Drive authorization tokens, and bidirectional relationships. |
| [`GameEntity.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/entity/GameEntity.kt) | Entity (`GameEntity`) | `games` | Primary game catalog representation storing pricing, discounts, release dates, hype scores, and JSONB structures. |
| [`WishlistItem.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/entity/WishlistItem.kt) | Entity (`WishlistItem`) | `wishlist_items` | Join model establishing a user's wishlisted titles with a compound unique constraint on `(user_id, game_id)`. |
| [`RefreshToken.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/entity/RefreshToken.kt) | Entity (`RefreshToken`) | `refresh_tokens` | Stores SHA-256 hashed refresh tokens and expiration timestamps mapped to the owning user. |
| [`DriveSyncLog.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/entity/DriveSyncLog.kt) | Entity (`DriveSyncLog`) | `drive_sync_logs` | Task record tracking asynchronous Google Drive cloud media synchronization states and error logs. |
| [`Role.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/entity/enums/Role.kt) | Enum (`Role`) | — | RBAC security roles (`USER`, `ADMIN`) mapping fine-grained Spring Security authorities. |
| [`UserStatus.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/entity/enums/UserStatus.kt) | Enum (`UserStatus`) | — | User operational status flags (`ACTIVE`, `BANNED`). |
| [`SyncStatus.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/entity/enums/SyncStatus.kt) | Enum (`SyncStatus`) | — | State machine stages for background cloud backup tasks (`PENDING`, `SUCCESS`, `FAILED`). |

---

## Detailed Entity Schemas & Relationships

### 1. `User` (`app_users`)
- **Primary Key**: `id: Long` (Auto-incrementing `IDENTITY`).
- **Unique Constraints**: `email`, `provider_id`.
- **OAuth2 Attributes**:
  - `driveLinked: Boolean`: Flag indicating whether the user has authorized Google Drive backups.
  - `googleRefreshToken: String?`: Encrypted/offline Google refresh token (`@JsonIgnore` to prevent exposure via REST responses).
- **Child Collections**:
  - `refreshTokens`: Bidirectional `@OneToMany` with `CascadeType.ALL` and `orphanRemoval = true`.
  - `wishlistItems`: Bidirectional `@OneToMany` with `CascadeType.ALL` and `orphanRemoval = true`.
  - `driveSyncLogs`: Bidirectional `@OneToMany` with `CascadeType.ALL` and `orphanRemoval = true`.

### 2. `GameEntity` (`games`)
- **Primary Key**: `id: String` (Matches external catalog identifier, e.g. ITAD UUID or IGDB ID).
- **Relational Categories**: `@ElementCollection` mapping to the secondary join table `game_categories` with eager fetching.
- **PostgreSQL JSONB Columns**:
  - `screenshots`: `List<String>?`
  - `genres`: `List<String>?`
  - `platforms`: `List<String>?`
  - `systemRequirements`: `List<SystemRequirement>?`
  - `otherStores`: `List<StoreDeal>?`
- **Cache Timestamp**: `lastEnrichedAt: Instant?` tracks whether external details from Steam Storefront have been merged.

### 3. `WishlistItem` (`wishlist_items`)
- **Compound Unique Constraint**: `(user_id, game_id)` ensures a user cannot bookmark the same title multiple times.
- **Associations**: Lazy `@ManyToOne` referencing the owning `User`.

### 4. `RefreshToken` (`refresh_tokens`)
- **Token Security**: Column `token` stores an SHA-256 cryptographic digest rather than raw plain text.
- **Expiration**: `expiryDate: Instant` evaluated during token rotation workflows.
