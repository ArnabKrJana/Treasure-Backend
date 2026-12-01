# Package `com.treasure.treasurebackend.util`

## Overview

The `util` package provides cross-cutting domain constants, scheduled job configuration parameters, HTTP request helper extensions, deal categorizations, and entity transformation mappers for the **Treasure Backend** platform.

This package serves as the core utility and translation layer, enabling seamless integration between external upstream APIs (IsThereAnyDeal, IGDB, Steam, Google OAuth2, Twitch) and the internal PostgreSQL persistence domain.

---

## Utility Files & Responsibilities

| File | Type | Key Responsibilities |
| :--- | :--- | :--- |
| [`Constants.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/util/Constants.kt) | `data object` | Centralized repository for upstream API base URLs (Google, ITAD, Steam, IGDB, Twitch), HTTP header names, Bearer prefixes, and Redis cache keys. |
| [`DealCategory.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/util/DealCategory.kt) | `enum class` | Domain taxonomy for classifying video game deals into dynamic curation categories (`HOT_DEALS`, `LOWEST_PRICE`, `SEARCH`, `MOST_ANTICIPATED`, `MAC_COMPATIBLE`, `LINUX_COMPATIBLE`, `NONE`). |
| [`HttpUtils.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/util/HttpUtils.kt) | Extension Functions | Servlet utility extensions on `HttpServletRequest` for extracting and sanitizing Bearer access tokens from HTTP Authorization headers. |
| [`JobConstants.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/util/JobConstants.kt) | `data object` | Execution rates and cron expressions governing tiered scheduled synchronization jobs (Tier 1 fast sync, Tier 2 daily sync, Tier 3 weekly garbage collection). |
| [`Mappers.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/util/Mappers.kt) | Extension Functions | Extension mappers transforming upstream external DTOs (`ItadDealItemDto`, `ItadSearchItemDto`, `IgdbGameDto`) into standard persistent `GameEntity` domain instances. |
| [`RequirementType.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/util/RequirementType.kt) | `enum class` | Classification enum for PC system hardware specifications (`MINIMUM`, `MAXIMUM`). |
| [`RetryUtils.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/util/RetryUtils.kt) | Coroutine Helper | Non-blocking exponential-backoff retry utility (`retryTransient`) for suspending external API and DB operations. |

---

## Detailed Business Logic & Transformation Mechanics

### 1. `Constants`
- **Upstream Service Endpoints**:
  - `GOOGLEAPI_SLASH_TOKEN_URL`: Google OAuth 2.0 token endpoint for exchanging refresh tokens.
  - `ITAD_URL`: IsThereAnyDeal REST API base URL.
  - `STEAM_URL`: Steam Storefront Web API base URL.
  - `IGDB_BASE_URL`: Internet Game Database (IGDB) v4 API base URL.
  - `TWITCH_AUTH_URL`: Twitch OAuth2 endpoint used for generating app access tokens required by IGDB.
- **HTTP Header Standards**: Standardized string keys for `Client-ID`, `Authorization`, and `Bearer ` prefixes.
- **Cache Key Namespaces**: Standardized Redis key prefix `twitch:access_token` for caching Twitch app-access tokens.

### 2. `DealCategory`
- Maps UI feed categories to internal persistence tags stored in the `game_categories` collection table:
  - `HOT_DEALS`: Games with significant discounts and high community activity.
  - `LOWEST_PRICE`: Historical or all-time lowest prices across verified digital storefronts.
  - `SEARCH`: Ephemeral deal results returned from user search queries.
  - `MOST_ANTICIPATED`: Unreleased or upcoming games with high hype scores (sourced from IGDB).
  - `MAC_COMPATIBLE`: Deals verified for macOS compatibility.
  - `LINUX_COMPATIBLE`: Deals verified for Linux/SteamOS compatibility.
  - `NONE`: Fallback unassigned category.

### 3. `HttpUtils`
- `HttpServletRequest.extractAccessToken()`:
  - Inspects the incoming `Authorization` header.
  - Verifies presence of the `Bearer ` prefix.
  - Safely extracts the token substring after the prefix or returns an empty string `""` if absent or malformed, preventing `NullPointerException`s in downstream filters.

### 4. `JobConstants`
- **Execution Schedules**:
  - `TIER_1_FAST_SYNC_RATE`: `14400000L` ms (every 4 hours) — refreshes hot deals, lowest prices, and wishlisted title prices.
  - `TIER_2_DAILY_SYNC_CRON`: `"0 0 3 * * *"` (Daily at 3:00 AM server time) — refreshes anticipated games and upcoming release catalogs from IGDB.
  - `TIER_3_WEEKLY_GC_CRON`: `"0 0 4 * * SUN"` (Weekly on Sundays at 4:00 AM server time) — purges orphaned games not linked to any category or user wishlist.

### 5. `Mappers`
- **`ItadDealItemDto.toEntity(categoryName: DealCategory)`**:
  - Extracts pricing, discount cuts, shop distributor names, banner/box-art assets, and supported platforms.
  - Initializes unpopulated fields (`upVotes`, `systemRequirements`, etc.) as `null` for subsequent Steam storefront enrichment.
  - Assigns the specified deal category tag.
- **`ItadSearchItemDto.toEntity()`**:
  - Maps basic search candidate records with fallback 0.0 pricing and assigns the `SEARCH` category tag.
- **`IgdbGameDto.toEntity(categoryName: DealCategory)`**:
  - Extracts Steam App ID from external game links (`category == 1`) to ensure consistent ID alignment across storefronts.
  - Synthesizes CDN image URLs (`https://images.igdb.com/igdb/image/upload/t_cover_big/{id}.jpg` and `t_1080p/{id}.jpg`) from raw IGDB hash identifiers.
  - Captures release dates and community hype scores.

### 6. `RetryUtils`
- **`retryTransient(...)`**:
  - Executes suspending blocks with configurable `maxAttempts`, `initialDelayMs`, exponential `multiplier`, and a `shouldRetry` predicate using non-blocking `kotlinx.coroutines.delay`.
  - Immediately rethrows `CancellationException` to preserve structured concurrency.
