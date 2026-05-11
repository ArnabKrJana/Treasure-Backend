package com.treasure.treasurebackend.job

import com.treasure.treasurebackend.repository.GameRepository
import com.treasure.treasurebackend.service.GameService
import com.treasure.treasurebackend.util.DealCategory
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class GameSyncJob(
    private val gameRepository: GameRepository,
    private val gameService: GameService,
    private val redisTemplate: StringRedisTemplate
) {
    private val logger = LoggerFactory.getLogger(GameSyncJob::class.java)

    // Runs every 12 hours (43,200,000 ms).
    // You can override this in application.yaml using: sync.job.rate
    @Scheduled(fixedRateString = "\${sync.job.rate:43200000}")
    @Transactional
    fun syncGameDeals() {
        logger.info("🛠️ Starting Scheduled Game Sync Job...")

        try {
            // 1. Wipe stale data from PostgreSQL
            logger.info("Wiping stale PostgreSQL data...")
            gameRepository.deleteByCategory(DealCategory.HOT_DEALS.name)
            gameRepository.deleteByCategory(DealCategory.LOWEST_PRICE.name)

            // If you added Anticipated to the enum:
            // gameRepository.deleteByCategory(DealCategory.MOST_ANTICIPATED.name)

            // 2. Wipe the IGDB Total Count Cache from Redis
            logger.info("Clearing Redis pagination keys...")
            redisTemplate.delete("igdb:anticipated:total_count")

            // 3. Pre-warm the cache (Bridging Sync -> Async using runBlocking)
            runBlocking {
                logger.info("Pre-warming HOT_DEALS (Page 0)...")
                gameService.getItadDealsPaged(DealCategory.HOT_DEALS.name, page = 0, size = 40)

                logger.info("Pre-warming LOWEST_PRICE (Page 0)...")
                gameService.getItadDealsPaged(DealCategory.LOWEST_PRICE.name, page = 0, size = 40)

                // logger.info("Pre-warming MOST_ANTICIPATED (Page 0)...")
                // gameService.getIgdbAnticipatedPaged(page = 0, size = 40)
            }

            logger.info("✅ Game Sync Job completed successfully.")

        } catch (e: Exception) {
            logger.error("❌ Error during Game Sync Job: ${e.message}", e)
        }
    }
}