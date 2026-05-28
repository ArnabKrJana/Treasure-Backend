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

@Service
class WishlistServiceImpl(
    private val wishlistRepository: WishlistItemRepository,
    private val userRepository: UserRepository,
    private val redisTemplate: StringRedisTemplate,
    private val gameRepository: GameRepository,
    private val gameService: GameService // INJECTED GAME SERVICE FOR HEALING
) : WishlistItemService {

    private val logger = LoggerFactory.getLogger(javaClass)

    override suspend fun getWishlistGames(user: User): List<String> = withContext(Dispatchers.IO) {
        // Returns just the list of Game IDs the user has liked
        return@withContext wishlistRepository.findGameIdsByUserId(user.id)
    }

    override suspend fun toggleWishlist(userId: Long, gameId: String): String = withContext(Dispatchers.IO) {
        // 1. Check if the game is already in this user's wishlist
        val existingItem = wishlistRepository.findByUserIdAndGameId(userId, gameId)

        if (existingItem != null) {
            // 2a. It exists! Remove it.
            wishlistRepository.delete(existingItem)
            return@withContext "Removed from wishlist"
        } else {
            // 2b. It doesn't exist! Create proxy and Add it.
            val userProxy = userRepository.getReferenceById(userId)
            val newItem = WishlistItem(user = userProxy, gameId = gameId)
            wishlistRepository.save(newItem)
            return@withContext "Added to wishlist"
        }
    }

    override suspend fun getWishlistPrices(userId: Long): Map<String, String> = withContext(Dispatchers.IO) {
        // 1. Get ONLY the games this specific user cares about
        val gameIds = wishlistRepository.findGameIdsByUserId(userId)

        // 2. Fetch all their prices from Redis instantly
        val priceMap = mutableMapOf<String, String>()

        gameIds.forEach { gameId ->
            val cachedPriceJson = redisTemplate.opsForValue().get("wishlist:price:$gameId")
            if (cachedPriceJson != null) {
                priceMap[gameId] = cachedPriceJson
            }
        }

        return@withContext priceMap
    }

    // 3. THE SELF-HEALING LOGIC
    override suspend fun getDetailedWishlist(userId: Long): List<GameEntity> = withContext(Dispatchers.IO) {
        // 1. Get the list of IDs the user has wishlisted
        val gameIds = wishlistRepository.findGameIdsByUserId(userId)

        if (gameIds.isEmpty()) {
            return@withContext emptyList()
        }

        // 2. Fetch what we currently have in the local database
        val existingGames = gameRepository.findAllById(gameIds)
        val existingGameIds = existingGames.map { it.id }.toSet()

        // 3. Find out which games are "ghosts" (in wishlist, but missing from games table)
        val missingGameIds = gameIds.filterNot { existingGameIds.contains(it) }

        if (missingGameIds.isEmpty()) {
            // Everything is perfectly matched! Return the games.
            return@withContext existingGames
        }

        // 4. SELF-HEALING: We have missing games! Let's heal the database.
        logger.warn("Found ${missingGameIds.size} missing games in wishlist for user $userId. Healing database...")

        val missingEntities = missingGameIds.map { id ->
            // Fully populated dummy entity to satisfy Kotlin's strict null-safety compilation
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

        // 5. Combine the existing games with the newly healed games and return to Android
        return@withContext existingGames + healedGames
    }
}