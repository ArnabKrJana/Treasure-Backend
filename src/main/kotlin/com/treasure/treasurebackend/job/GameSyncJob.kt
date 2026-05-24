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

@Component
class GameSyncJob(
    private val gameRepository: GameRepository,
    private val wishlistRepository: WishlistItemRepository,
    private val gameService: GameService,
    private val itadClient: ItadApiClient,
    private val redisTemplate: StringRedisTemplate
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Scheduled(fixedRate = JobConstants.TIER_1_FAST_SYNC_RATE)
    fun executeTier1FastSync() {
        logger.info("⏱️ TIER 1 SYNC START: Cleaning and pre-warming fast-moving feeds...")

        val categoriesToWipe = listOf(
            DealCategory.HOT_DEALS.name,
            DealCategory.LOWEST_PRICE.name,
            DealCategory.MAC_COMPATIBLE.name,
            DealCategory.LINUX_COMPATIBLE.name
        )

        // 1. Wipe these specific tags from ALL games
        gameRepository.clearCategoriesFromAllGames(categoriesToWipe)

        // 2. Pre-Warm the Database Sequentially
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
                    // Wait to respect API limits
                    delay(500.milliseconds)
                } catch (e: Exception) {
                    logger.error("Failed to pre-warm category: $category", e)
                }
            }
        }
        logger.info("✅ TIER 1 SYNC COMPLETE.")
    }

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
                        // Inside executeTier4WishlistPriceEngine
                        val response = itadClient.getPriceOverview("IN", "61,35,16", chunk)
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

    @Scheduled(cron = JobConstants.TIER_2_DAILY_SYNC_CRON)
    fun executeTier2SlowSync() {
        logger.info("📅 TIER 2 SYNC START: Refreshing Anticipated Games...")

        // 1. Wipe old Anticipated tags
        gameRepository.clearCategoriesFromAllGames(listOf(DealCategory.MOST_ANTICIPATED.name))
        redisTemplate.delete("igdb:anticipated:total_count")

        // 2. Pre-Warm
        runBlocking {
            try {
                gameService.getIgdbAnticipatedPaged(0, 10)
            } catch (e: Exception) {
                logger.error("Failed to pre-warm Anticipated games", e)
            }
        }
        logger.info("✅ TIER 2 SYNC COMPLETE.")
    }

    @Scheduled(cron = JobConstants.TIER_3_WEEKLY_GC_CRON)
    fun executeTier3GarbageCollection() {
        logger.info("🧹 TIER 3 GC START: Purging orphaned games...")

        // 1. Wipe SEARCH tags so they don't stay in the DB forever
        gameRepository.clearCategoriesFromAllGames(listOf(DealCategory.SEARCH.name))

        // 2. Delete any game that now has NO tags and NO wishlists!
        gameRepository.deleteOrphanedGames()

        logger.info("✅ TIER 3 GC COMPLETE. Database is clean.")
    }
}