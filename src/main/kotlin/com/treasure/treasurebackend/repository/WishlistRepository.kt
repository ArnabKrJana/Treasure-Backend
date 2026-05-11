package com.treasure.treasurebackend.repository

import com.treasure.treasurebackend.entity.WishlistItem
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
interface WishlistRepository : JpaRepository<WishlistItem, Long> {

    /**
     * TIER 4 USE:
     * Grabs a distinct, deduplicated list of every game ID currently saved by ANY user.
     * We use this to fetch fresh prices from ITAD.
     */
    @Query("SELECT DISTINCT w.gameId FROM WishlistItem w")
    fun findAllDistinctGameIds(): List<String>
}