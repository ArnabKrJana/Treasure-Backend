package com.treasure.treasurebackend.service.impl

import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.WishlistItem
import com.treasure.treasurebackend.repository.GameRepository
import com.treasure.treasurebackend.repository.UserRepository
import com.treasure.treasurebackend.repository.WishlistItemRepository
import com.treasure.treasurebackend.service.GameService
import com.treasure.treasurebackend.service.WishlistItemService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service

/**
 * Concrete implementation of [WishlistItemService] handling personal wishlist operations,
 * Redis pricing lookups, and automated catalog self-healing for missing wishlist games.
 *
 * All operations execute within `Dispatchers.IO` for non-blocking asynchronous execution.
 *
 * @property wishlistRepository Persistence repository for user wishlist associations.
 * @property userRepository Persistence repository for user entity proxy lookups.
 * @property redisTemplate Template for fast access to cached wishlist price data.
 * @property gameRepository Persistence repository for video game entities.
 * @property gameService Game domain service used for entity ingestion and catalog self-healing.
 */
@Service
class WishlistServiceImpl(
    private val wishlistRepository: WishlistItemRepository,
    private val userRepository: UserRepository,
    private val redisTemplate: StringRedisTemplate,
    private val gameRepository: GameRepository,
    private val gameService: GameService
) : WishlistItemService {

    private val logger = LoggerFactory.getLogger(javaClass)

    /**
     * Retrieves all game IDs saved in the specified user's wishlist.
     *
     * @param user The [User] entity whose wishlist items are queried.
     * @return List of game ID strings.
     */
    override suspend fun getWishlistGames(user: User): List<String> = withContext(Dispatchers.IO) {
        return@withContext wishlistRepository.findGameIdsByUserId(user.id)
    }

    /**
     * Toggles an item in the user's wishlist: deletes if present, persists new [WishlistItem] if absent.
     *
     * @param userId The database ID of the user.
     * @param gameId The game ID string to toggle.
     * @return Confirmation message: `"Removed from wishlist"` or `"Added to wishlist"`.
     */
    override suspend fun toggleWishlist(userId: Long, gameId: String): String = withContext(Dispatchers.IO) {
        val existingItem = wishlistRepository.findByUserIdAndGameId(userId, gameId)

        if (existingItem != null) {
            wishlistRepository.delete(existingItem)
            return@withContext "Removed from wishlist"
        } else {
            val userProxy = userRepository.getReferenceById(userId)
            val newItem = WishlistItem(user = userProxy, gameId = gameId)
            wishlistRepository.save(newItem)
            return@withContext "Added to wishlist"
        }
    }

    /**
     * Retrieves cached price records from Redis for all games in the specified user's wishlist.
     *
     * @param userId The database identifier of the user.
     * @return Map of game IDs to their cached pricing JSON strings.
     */
    override suspend fun getWishlistPrices(userId: Long): Map<String, String> = withContext(Dispatchers.IO) {
        val gameIds = wishlistRepository.findGameIdsByUserId(userId)

        val priceMap = mutableMapOf<String, String>()

        gameIds.forEach { gameId ->
            val cachedPriceJson = redisTemplate.opsForValue().get("wishlist:price:$gameId")
            if (cachedPriceJson != null) {
                priceMap[gameId] = cachedPriceJson
            }
        }

        return@withContext priceMap
    }

    /**
     * Retrieves detailed [GameEntity] records for all games in the user's wishlist, automatically
     * healing the database if any game entity is missing from the local database.
     *
     * @param userId The database ID of the user.
     * @return Complete list of [GameEntity] records for the user's wishlist items.
     */
    override suspend fun getDetailedWishlist(userId: Long): List<GameEntity> = withContext(Dispatchers.IO) {
        val gameIds = wishlistRepository.findGameIdsByUserId(userId)

        if (gameIds.isEmpty()) {
            return@withContext emptyList()
        }

        val existingGames = gameRepository.findAllById(gameIds)
        val existingGameIds = existingGames.map { it.id }.toSet()

        val missingGameIds = gameIds.filterNot { existingGameIds.contains(it) }

        if (missingGameIds.isEmpty()) {
            return@withContext existingGames
        }

        logger.warn("Found ${missingGameIds.size} missing games in wishlist for user $userId. Healing database...")

        val missingEntities = missingGameIds.map { id ->
            GameEntity(
                id = id,
                title = "Restoring Data...",
                thumbnail = null,
                primaryStore = null,
                originalPrice = null,
                currentPrice = null,
                discountPercent = null,
                upVotes = null,
                upVoteColor = null,
                expectedReleaseDate = null,
                hypeScore = null,
                description = null,
                developer = null,
                publisher = null,
                franchise = null,
                releaseDate = null,
                maturityRating = null,
                trailerUrl = null,
                screenshots = null,
                genres = null,
                platforms = null,
                systemRequirements = null,
                otherStores = null
            )
        }

        val healedGames = gameService.mergeAndSaveGames(missingEntities)

        return@withContext existingGames + healedGames
    }
}
