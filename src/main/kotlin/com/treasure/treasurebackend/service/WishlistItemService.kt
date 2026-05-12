package com.treasure.treasurebackend.service

interface WishlistItemService {

    suspend fun toggleWishlist(userId: Long, gameId: String): String
    suspend fun getWishlistPrices(userId: Long): Map<String, String>
}