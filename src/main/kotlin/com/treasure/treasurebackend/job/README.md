# Package `com.treasure.treasurebackend.job`

## Overview

The `job` package provides scheduled background synchronization tasks, catalog pre-warming routines, and database maintenance mechanisms for the **Treasure Backend** platform.

Operated by Spring's `@Scheduled` engine, these jobs run autonomously in the background to ensure that deals, storefront pricing, upcoming release calendars, and community wishlist tracking remain accurate without incurring synchronous API overhead during user requests.

---

## Files in Package

| File | Component | Schedule Pattern | Description |
| :--- | :--- | :--- | :--- |
| [`GameSyncJob.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/job/GameSyncJob.kt) | `@Component GameSyncJob` | Multi-tier (`fixedRate`, `cron`) | Executes tiered background catalog synchronization, pre-warming, wishlist price polling, and database garbage collection. |

---

## Detailed Architecture & Multi-Tier Business Logic

`GameSyncJob` implements a 4-tier data lifecycle architecture:

### Tier 1: Fast Deal Synchronization (`executeTier1FastSync`)
- **Interval**: Fixed delay of 4 hours (`14,400,000` ms).
- **Target Categories**: `HOT_DEALS`, `LOWEST_PRICE`, `MAC_COMPATIBLE`, `LINUX_COMPATIBLE`.
- **Workflow**:
  1. Purges existing association tags from the `game_categories` collection table for fast-moving categories to ensure fresh deal states.
  2. Sequentially pre-warms the database by invoking `gameService.getItadDealsPaged()` and `gameService.getPlatformSpecificDealsPaged()` for page 0 (top 40 deals).
  3. Enforces a 500-millisecond delay between category requests using Kotlin coroutines (`delay(500.milliseconds)`) to respect IsThereAnyDeal API rate limits.

### Tier 2: Slow Catalog & Anticipated Games Sync (`executeTier2SlowSync`)
- **Interval**: Daily at 3:00 AM server time (`0 0 3 * * *`).
- **Target**: Upcoming and highly anticipated video game releases from IGDB.
- **Workflow**:
  1. Purges old `MOST_ANTICIPATED` category tags across all persisted games.
  2. Evicts the cached count key `igdb:anticipated:total_count` from Redis to force re-calculation.
  3. Pre-warms the first page of anticipated titles via `gameService.getIgdbAnticipatedPaged(0, 10)`.

### Tier 3: Database Pruning & Garbage Collection (`executeTier3GarbageCollection`)
- **Interval**: Weekly on Sunday at 4:00 AM server time (`0 0 4 * * SUN`).
- **Target**: Temporary search records and orphaned game entries.
- **Workflow**:
  1. Purges transient `SEARCH` tags from `game_categories` so user search queries do not persist indefinitely.
  2. Executes native SQL garbage collection via `gameRepository.deleteOrphanedGames()`:
     ```sql
     DELETE FROM games 
     WHERE id NOT IN (SELECT game_id FROM game_categories) 
       AND id NOT IN (SELECT game_id FROM wishlist_items)
     ```
     Guarantees that unbookmarked titles without active promotional deals are cleaned up, bounding storage costs.

### Tier 4: Wishlist Price Engine (`executeTier4WishlistPriceEngine`)
- **Interval**: Fixed delay of 4 hours (`14,400,000` ms).
- **Target**: Real-time price tracking for all games currently saved on any user wishlist.
- **Workflow**:
  1. Discovers all distinct game IDs across all wishlists via `wishlistRepository.findAllDistinctGameIds()`.
  2. Chunks game IDs into batches of 50 to optimize payload size and avoid URL length limits.
  3. Dispatches concurrent coroutine jobs (`launch(Dispatchers.IO)`) querying ITAD's price overview endpoint for regional prices (IN).
  4. Stores current and original prices as JSON strings in Redis with a 4-hour TTL (`wishlist:price:{id}`).
