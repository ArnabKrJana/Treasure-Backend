package com.treasure.treasurebackend.job

import com.treasure.treasurebackend.repository.GameRepository
import com.treasure.treasurebackend.service.GameService
import com.treasure.treasurebackend.client.ItadApiClient // Adjust to your actual client import
import com.treasure.treasurebackend.repository.WishlistItemRepository
import com.treasure.treasurebackend.util.DealCategory
import com.treasure.treasurebackend.util.JobConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.util.concurrent.TimeUnit

@Component
class GameSyncJob(
    private val gameRepository: GameRepository,
    private val wishlistRepository: WishlistItemRepository,
    private val gameService: GameService,
    private val itadClient: ItadApiClient,
    private val redisTemplate: StringRedisTemplate // For Tier 4 Wishlist caching
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    // ========================================================================
    // TIER 1: FAST SYNC (Prices & Feeds)
    // Runs every 4 hours
    // ========================================================================
    @Scheduled(fixedRate = JobConstants.TIER_1_FAST_SYNC_RATE)
    fun executeTier1FastSync() {
        logger.info("⏱️ TIER 1 SYNC START: Cleaning and pre-warming fast-moving feeds...")

        val categoriesToWipe = listOf(
            DealCategory.HOT_DEALS.name,
            DealCategory.LOWEST_PRICE.name,
            DealCategory.MAC_COMPATIBLE.name,
            DealCategory.LINUX_COMPATIBLE.name
        )

        // 1. Delete & Demote
        gameRepository.deleteUnsavedGamesByCategories(categoriesToWipe)
        gameRepository.demoteSavedGamesToNone(categoriesToWipe)

        // 2. Pre-Warm the Database (Using Coroutines to fetch them concurrently!)
        runBlocking {
            val jobs = categoriesToWipe.map { category ->
                launch(Dispatchers.IO) {
                    try {
                        // Adjust the platform ID logic if needed for Mac/Linux
                        if (category == DealCategory.MAC_COMPATIBLE.name) {
                            gameService.getPlatformSpecificDealsPaged(0, 40, 2)
                        } else if (category == DealCategory.LINUX_COMPATIBLE.name) {
                            gameService.getPlatformSpecificDealsPaged(0, 40, 3)
                        } else {
                            gameService.getItadDealsPaged(category, 0, 40)
                        }
                    } catch (e: Exception) {
                        logger.error("Failed to pre-warm category: $category", e)
                    }
                }
            }
            jobs.joinAll() // Wait for all 4 feeds to finish fetching
        }
        logger.info("✅ TIER 1 SYNC COMPLETE.")
    }

    // ========================================================================
    // TIER 4: WISHLIST PRICE ENGINE
    // Runs every 4 hours (Can safely run right after Tier 1)
    // ========================================================================
    @Scheduled(fixedRate = JobConstants.TIER_1_FAST_SYNC_RATE)
    fun executeTier4WishlistPriceEngine() {
        logger.info("💰 TIER 4 SYNC START: Fetching fresh prices for all wishlisted games...")

        // 1. Get every unique game ID that users care about
        val gameIds = wishlistRepository.findAllDistinctGameIds()
        if (gameIds.isEmpty()) return

        // 2. Chunk them to avoid massive URL parameters (ITAD usually accepts ~50 at a time)
        val chunks = gameIds.chunked(50)

        runBlocking {
            chunks.forEach { chunk ->
                launch(Dispatchers.IO) {
                    try {
                        val response = itadClient.getPriceOverview("IN", listOf(61,35,16), chunk)

                        // 3. Save directly to Redis RAM with a 4-hour TTL
                        response.prices?.forEach { priceItem ->
                            val currentPrice = priceItem.current?.price?.amount
                            val originalPrice = priceItem.current?.regular?.amount

                            // Create a simple JSON string (or use Jackson to serialize a DTO)
                            val priceJson = """{"current": $currentPrice, "original": $originalPrice}"""

                            redisTemplate.opsForValue().set(
                                "wishlist:price:${priceItem.id}",
                                priceJson,
                                4, // 4 Hours
                                TimeUnit.HOURS
                            )
                        }
                    } catch (e: Exception) {
                        logger.error("Failed to fetch wishlist prices for chunk", e)
                    }
                }
            }
        }
        logger.info("✅ TIER 4 SYNC COMPLETE. Redis is populated with fresh prices.")
    }

    // ========================================================================
    // TIER 2: SLOW SYNC (Anticipated Games)
    // Runs daily at 3:00 AM
    // ========================================================================
    @Scheduled(cron = JobConstants.TIER_2_DAILY_SYNC_CRON)
    fun executeTier2SlowSync() {
        logger.info("📅 TIER 2 SYNC START: Refreshing Anticipated Games...")

        val category = listOf(DealCategory.MOST_ANTICIPATED.name)

        // 1. Delete & Demote
        gameRepository.deleteUnsavedGamesByCategories(category)
        gameRepository.demoteSavedGamesToNone(category)

        // 2. Wipe the total count cache from Redis
        redisTemplate.delete("igdb:anticipated:total_count")

        // 3. Pre-Warm
        runBlocking {
            try {
                gameService.getIgdbAnticipatedPaged(0, 10)
            } catch (e: Exception) {
                logger.error("Failed to pre-warm Anticipated games", e)
            }
        }
        logger.info("✅ TIER 2 SYNC COMPLETE.")
    }

    // ========================================================================
    // TIER 3: GARBAGE COLLECTION
    // Runs weekly on Sunday at 4:00 AM
    // ========================================================================
    @Scheduled(cron = JobConstants.TIER_3_WEEKLY_GC_CRON)
    fun executeTier3GarbageCollection() {
        logger.info("🧹 TIER 3 GC START: Purging orphaned SEARCH and NONE games...")

        gameRepository.deleteOrphanedSearchAndNoneGames()

        logger.info("✅ TIER 3 GC COMPLETE. Database is clean.")
    }
}