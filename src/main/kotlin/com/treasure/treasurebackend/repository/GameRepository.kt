package com.treasure.treasurebackend.repository

import com.treasure.treasurebackend.entity.GameEntity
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

    fun findByCategory(category: String, pageable: Pageable): Page<GameEntity>

    // This completely replaces your Room @Query("SELECT * FROM deals WHERE category = :category")
    // Spring Boot automatically translates this method name into a paginated SQL query!
    fun findByCategoryOrderByExpectedReleaseDateDesc(
        category: String,
        pageable: Pageable
    ): Page<GameEntity>

    // For checking if a game needs enrichment
    fun findByIdAndLastEnrichedAtIsNotNull(id: String): GameEntity?


    @Modifying
    @Transactional
    @Query("DELETE FROM GameEntity g WHERE g.category = :category")
    fun deleteByCategory(category: String)
// ========================================================================
    // TIER 1 & TIER 2: DELETE & DEMOTE QUERIES
    // ========================================================================

    /**
     * Step 1: DELETE games in the target categories ONLY IF they are NOT in the wishlist.
     */
    @Modifying
    @Transactional
    @Query(
        """
        DELETE FROM GameEntity g 
        WHERE g.category IN :categories 
        AND g.id NOT IN (SELECT w.gameId FROM WishlistItem w)
    """
    )
    fun deleteUnsavedGamesByCategories(@Param("categories") categories: List<String>)

    /**
     * Step 2: DEMOTE the surviving games in the target categories to "NONE".
     */
    @Modifying
    @Transactional
    @Query(
        """
        UPDATE GameEntity g 
        SET g.category = 'NONE' 
        WHERE g.category IN :categories 
        AND g.id IN (SELECT w.gameId FROM WishlistItem w)
    """
    )
    fun demoteSavedGamesToNone(@Param("categories") categories: List<String>)


    // ========================================================================
    // TIER 3: GARBAGE COLLECTION QUERIES
    // ========================================================================

    /**
     * Wipes old SEARCH and NONE games that are no longer wishlisted by anyone.
     */
    @Modifying
    @Transactional
    @Query(
        """
        DELETE FROM GameEntity g 
        WHERE g.category IN ('SEARCH', 'NONE') 
        AND g.id NOT IN (SELECT w.gameId FROM WishlistItem w)
    """
    )
    fun deleteOrphanedSearchAndNoneGames()
}
/*
By just passing PageRequest.of(page, size) from your Controller into this method,
 Spring Boot automatically adds LIMIT and OFFSET to the PostgreSQL query, giving
 your Android RemoteMediator exactly what it expects.
 */