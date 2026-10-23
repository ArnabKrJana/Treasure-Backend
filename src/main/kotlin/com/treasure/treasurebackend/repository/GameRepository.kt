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

/**
 * Spring Data JPA repository for [GameEntity] persistence and catalog maintenance.
 *
 * Provides paginated querying of games categorized into dynamic deal buckets, checks for
 * metadata enrichment freshness, and performs high-performance native SQL bulk deletions
 * for synchronizing category tags and garbage-collecting orphaned game records.
 */
@Repository
interface GameRepository : JpaRepository<GameEntity, String> {

    /**
     * Retrieves a paginated list of game entities that belong to the specified deal category.
     *
     * Queries the underlying element-collection table to identify games whose assigned category
     * set contains the requested [DealCategory].
     *
     * @param category The [DealCategory] to filter games by (e.g., TOP_RATED, DEALS, FREE).
     * @param pageable Pagination and sorting configuration.
     * @return A [Page] of [GameEntity] instances matching the requested category.
     */
    fun findByCategoriesContaining(category: DealCategory, pageable: Pageable): Page<GameEntity>

    /**
     * Finds a game by its unique identifier only if it has already been enriched with external metadata.
     *
     * Used to prevent redundant external API calls when verifying whether a title has already
     * been populated with Steam or IGDB details.
     *
     * @param id The unique game identifier.
     * @return The enriched [GameEntity] if found and already enriched, or `null` otherwise.
     */
    fun findByIdAndLastEnrichedAtIsNotNull(id: String): GameEntity?

    /**
     * Bulk-deletes category assignments from the secondary `game_categories` collection table for specified category names.
     *
     * Invoked prior to scheduled data synchronization runs to clear stale tags and prepare for fresh deal categorization.
     *
     * @param categories List of category name strings to purge from all games.
     */
    @Modifying
    @Transactional
    @Query("DELETE FROM game_categories WHERE category IN :categories", nativeQuery = true)
    fun clearCategoriesFromAllGames(@Param("categories") categories: List<String>)

    /**
     * Executes a native SQL cleanup query to delete orphaned games from the database.
     *
     * Removes games that are no longer associated with any active category in `game_categories`
     * and are not bookmarked in any user's wishlist in `wishlist_items`. This prevents unbounded
     * database growth from old deals.
     */
    @Modifying
    @Transactional
    @Query("""
        DELETE FROM games 
        WHERE id NOT IN (SELECT game_id FROM game_categories) 
        AND id NOT IN (SELECT game_id FROM wishlist_items)
    """, nativeQuery = true)
    fun deleteOrphanedGames()
}
