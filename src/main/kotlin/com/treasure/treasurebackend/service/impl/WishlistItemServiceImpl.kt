package com.treasure.treasurebackend.service.impl

import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.WishlistItem
import com.treasure.treasurebackend.repository.GameRepository
import com.treasure.treasurebackend.repository.UserRepository
import com.treasure.treasurebackend.repository.WishlistItemRepository
import com.treasure.treasurebackend.service.WishlistItemService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service

@Service
class WishlistServiceImpl(
    private val wishlistRepository: WishlistItemRepository,
    private val userRepository: UserRepository,
    private val redisTemplate: StringRedisTemplate,
    private val gameRepository: GameRepository
) : WishlistItemService {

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

    override suspend fun getDetailedWishlist(userId: Long): List<GameEntity> = withContext(Dispatchers.IO) {
        // 1. Get the list of IDs from the wishlist table
        val gameIds = wishlistRepository.findGameIdsByUserId(userId)

        if (gameIds.isEmpty()) {
            return@withContext emptyList()
        }

        // 2. Fetch the full Game Entities directly from Postgres!
        // Thanks to your Tier 3 GC, these are guaranteed to be here.
        return@withContext gameRepository.findAllById(gameIds)
    }


}