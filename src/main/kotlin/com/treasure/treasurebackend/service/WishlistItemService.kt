package com.treasure.treasurebackend.service

import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.entity.User

interface WishlistItemService {
    suspend fun getWishlistGames(user: User): List<String>
    suspend fun toggleWishlist(userId: Long, gameId: String): String
    suspend fun getWishlistPrices(userId: Long): Map<String, String>
    suspend fun getDetailedWishlist(userId: Long): List<GameEntity>
}