package com.treasure.treasurebackend.repository

import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.WishlistItem
import org.springframework.data.jpa.repository.JpaRepository

interface WishlistItemRepository : JpaRepository<WishlistItem, Long> {
    // Powers the GET /api/v1/users/wishlist endpoint
    fun findByUser(user: User): List<WishlistItem>

    // Checks if the user already liked a specific game
    fun existsByUserAndGameId(user: User, gameId: String): Boolean

    // Powers the DELETE /api/v1/users/wishlist/{gameId} endpoint
    fun deleteByUserAndGameId(user: User, gameId: String)
}
