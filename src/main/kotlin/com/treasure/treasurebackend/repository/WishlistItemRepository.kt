package com.treasure.treasurebackend.repository

import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.WishlistItem
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface WishlistItemRepository : JpaRepository<WishlistItem, Long> {
    // Powers the GET /api/v1/users/wishlist endpoint
    fun findByUser(user: User): List<WishlistItem>

    // Checks if the user already liked a specific game
    fun existsByUserAndGameId(user: User, gameId: String): Boolean

    // Powers the DELETE /api/v1/users/wishlist/{gameId} endpoint
    fun deleteByUserAndGameId(user: User, gameId: String)


    /**
     * TIER 4 USE:
     * Grabs a distinct, deduplicated list of every game ID currently saved by ANY user.
     * We use this to fetch fresh prices from ITAD.
     */
    @Query("SELECT DISTINCT w.gameId FROM WishlistItem w")
    fun findAllDistinctGameIds(): List<String>

    @Query("SELECT w.gameId FROM WishlistItem w WHERE w.user.id = :userId")
    fun findGameIdsByUserId(@Param("userId") userId: Long): List<String>

    // NEW: We need this to check if we should Add or Remove the item!
    fun findByUserIdAndGameId(userId: Long, gameId: String): WishlistItem?
}
