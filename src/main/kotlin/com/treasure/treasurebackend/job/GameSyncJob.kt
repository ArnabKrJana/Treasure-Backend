package com.treasure.treasurebackend.job

import com.treasure.treasurebackend.repository.GameRepository
import com.treasure.treasurebackend.service.GameService
import com.treasure.treasurebackend.client.ItadApiClient
import com.treasure.treasurebackend.repository.WishlistItemRepository
import com.treasure.treasurebackend.util.DealCategory
import com.treasure.treasurebackend.util.JobConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds

/**
 * Scheduled background job engine responsible for autonomous game catalog maintenance.
 *
 * Implements a multi-tier data pipeline:
 * - **Tier 1 (Fast Sync)**: Cleans and pre-warms high-velocity deal categories every 4 hours.
 * - **Tier 2 (Daily Sync)**: Synchronizes upcoming releases and community hype scores daily from IGDB.
 * - **Tier 3 (Weekly Garbage Collection)**: Purges stale search tags and deletes orphaned games from the database.
 * - **Tier 4 (Wishlist Price Engine)**: Concurrently updates regional prices for community-wishlisted titles in Redis.
 *
 * Employs Kotlin coroutines to balance concurrency, chunk external HTTP queries, and throttle
 * requests to prevent exceeding third-party API rate limits.
 *
 * @property gameRepository Persistence repository for game entities and native category maintenance queries.
 * @property wishlistRepository Repository for querying distinct wishlisted game IDs across all users.
 * @property gameService Application service providing deal fetching and catalog ingestion methods.
 * @property itadClient External HTTP client for IsThereAnyDeal REST endpoints.
 * @property redisTemplate Spring Redis template for managing volatile caches and price overviews.
 */
@Component
class GameSyncJob(
    private val gameRepository: GameRepository,
    private val wishlistRepository: WishlistItemRepository,
    private val gameService: GameService,
    private val itadClient: ItadApiClient,
    private val redisTemplate: StringRedisTemplate
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /**
     * Executes Tier 1 fast synchronization to refresh high-velocity promotional feeds.
     *
     * Runs at a fixed rate defined by [JobConstants.TIER_1_FAST_SYNC_RATE] (every 4 hours).
     * Purges existing tags for hot deals, lowest prices, and OS-specific deals, then pre-warms
     * the catalog sequentially with a 500ms delay between upstream calls to respect rate limits.
     */
    @Scheduled(fixedRate = JobConstants.TIER_1_FAST_SYNC_RATE)
    fun executeTier1FastSync() {
        logger.info("⏱️ TIER 1 SYNC START: Cleaning and pre-warming fast-moving feeds...")

        val categoriesToWipe = listOf(
            DealCategory.HOT_DEALS.name,
            DealCategory.LOWEST_PRICE.name,
            DealCategory.MAC_COMPATIBLE.name,
            DealCategory.LINUX_COMPATIBLE.name
        )

        gameRepository.clearCategoriesFromAllGames(categoriesToWipe)

        runBlocking {
            for (category in categoriesToWipe) {
                try {
                    if (category == DealCategory.MAC_COMPATIBLE.name) {
                        gameService.getPlatformSpecificDealsPaged(0, 40, 2)
                    } else if (category == DealCategory.LINUX_COMPATIBLE.name) {
                        gameService.getPlatformSpecificDealsPaged(0, 40, 3)
                    } else {
                        gameService.getItadDealsPaged(category, 0, 40)
                    }
                    delay(500.milliseconds)
                } catch (e: Exception) {
                    logger.error("Failed to pre-warm category: $category", e)
                }
            }
        }
        logger.info("✅ TIER 1 SYNC COMPLETE.")
    }

    /**
     * Executes Tier 4 wishlist price synchronization.
     *
     * Runs at a fixed rate of every 4 hours ([JobConstants.TIER_1_FAST_SYNC_RATE]).
     * Discovers all distinct game IDs across all registered user wishlists, partitions them
     * into chunks of 50, and dispatches parallel coroutines to fetch regional pricing overviews
     * from IsThereAnyDeal, caching the current and original prices in Redis with a 4-hour expiration.
     */
    @Scheduled(fixedRate = JobConstants.TIER_1_FAST_SYNC_RATE)
    fun executeTier4WishlistPriceEngine() {
        logger.info("💰 TIER 4 SYNC START: Fetching fresh prices for all wishlisted games...")
        val gameIds = wishlistRepository.findAllDistinctGameIds()
        if (gameIds.isEmpty()) return

        val chunks = gameIds.chunked(50)

        runBlocking {
            chunks.forEach { chunk ->
                launch(Dispatchers.IO) {
                    try {
                        val response = itadClient.getPriceOverview("IN", null, chunk)
                        response.prices.forEach { priceItem ->
                            val currentPrice = priceItem.current?.price?.amount
                            val originalPrice = priceItem.current?.regular?.amount
                            val priceJson = """{"current": $currentPrice, "original": $originalPrice}"""
                            redisTemplate.opsForValue()
                                .set("wishlist:price:${priceItem.id}", priceJson, 4, TimeUnit.HOURS)
                        }
                    } catch (e: Exception) {
                        logger.error("Failed to fetch wishlist prices for chunk", e)
                    }
                }
            }
        }
        logger.info("✅ TIER 4 SYNC COMPLETE.")
    }

    /**
     * Executes Tier 2 slow synchronization for upcoming and anticipated video games.
     *
     * Scheduled via cron expression [JobConstants.TIER_2_DAILY_SYNC_CRON] (daily at 3:00 AM server time).
     * Purges stale `MOST_ANTICIPATED` tags, clears the cached total count from Redis, and pre-warms
     * the top anticipated games catalog from IGDB.
     */
    @Scheduled(cron = JobConstants.TIER_2_DAILY_SYNC_CRON)
    fun executeTier2SlowSync() {
        logger.info("📅 TIER 2 SYNC START: Refreshing Anticipated Games...")

        gameRepository.clearCategoriesFromAllGames(listOf(DealCategory.MOST_ANTICIPATED.name))
        redisTemplate.delete("igdb:anticipated:total_count")

        runBlocking {
            try {
                gameService.getIgdbAnticipatedPaged(0, 10)
            } catch (e: Exception) {
                logger.error("Failed to pre-warm Anticipated games", e)
            }
        }
        logger.info("✅ TIER 2 SYNC COMPLETE.")
    }

    /**
     * Executes Tier 3 database garbage collection and catalog hygiene.
     *
     * Scheduled via cron expression [JobConstants.TIER_3_WEEKLY_GC_CRON] (weekly on Sunday at 4:00 AM server time).
     * Purges ephemeral `SEARCH` category tags and removes all orphaned games that no longer belong to
     * any deal category and are not bookmarked on any user wishlist.
     */
    @Scheduled(cron = JobConstants.TIER_3_WEEKLY_GC_CRON)
    fun executeTier3GarbageCollection() {
        logger.info("🧹 TIER 3 GC START: Purging orphaned games...")

        gameRepository.clearCategoriesFromAllGames(listOf(DealCategory.SEARCH.name))
        gameRepository.deleteOrphanedGames()

        logger.info("✅ TIER 3 GC COMPLETE. Database is clean.")
    }
}
