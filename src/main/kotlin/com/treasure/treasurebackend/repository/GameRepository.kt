package com.treasure.treasurebackend.repository

import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.util.DealCategory
import jakarta.transaction.Transactional
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface GameRepository : JpaRepository<GameEntity, String> {

    // Spring magically checks if the requested category is INSIDE the Set of categories
    fun findByCategoriesContaining(category: DealCategory, pageable: Pageable): Page<GameEntity>

    // For checking if a game needs enrichment
    fun findByIdAndLastEnrichedAtIsNotNull(id: String): GameEntity?

    // ========================================================================
    // TIER 1 & TIER 2: WIPE OLD TAGS BEFORE SYNC
    // ========================================================================
    @Modifying
    @Transactional
    @Query("DELETE FROM game_categories WHERE category IN :categories", nativeQuery = true)
    fun clearCategoriesFromAllGames(@Param("categories") categories: List<String>)


    // ========================================================================
    // TIER 3: GARBAGE COLLECTION
    // ========================================================================
    @Modifying
    @Transactional
    @Query("""
        DELETE FROM games 
        WHERE id NOT IN (SELECT game_id FROM game_categories) 
        AND id NOT IN (SELECT game_id FROM wishlist_items)
    """, nativeQuery = true)
    fun deleteOrphanedGames()
}