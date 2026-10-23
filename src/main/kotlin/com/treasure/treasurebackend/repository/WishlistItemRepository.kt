package com.treasure.treasurebackend.repository

import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.WishlistItem
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

/**
 * Spring Data JPA repository for [WishlistItem] persistence and querying.
 *
 * Provides methods for retrieving, verifying, and removing user wishlist bookmarks,
 * as well as lightweight projection queries for fetching game ID lists for individual
 * users or platform-wide background synchronization tasks.
 */
@Repository
interface WishlistItemRepository : JpaRepository<WishlistItem, Long> {

    /**
     * Retrieves all wishlist items associated with the specified user.
     *
     * Powers the user wishlist retrieval endpoint.
     *
     * @param user The [User] whose wishlist items should be retrieved.
     * @return List of [WishlistItem] entries belonging to the user.
     */
    fun findByUser(user: User): List<WishlistItem>

    /**
     * Checks whether a specific game is already bookmarked on the user's wishlist.
     *
     * @param user The [User] to check.
     * @param gameId The unique game identifier.
     * @return `true` if the game is already in the user's wishlist, `false` otherwise.
     */
    fun existsByUserAndGameId(user: User, gameId: String): Boolean

    /**
     * Deletes a wishlist entry for a specific game and user.
     *
     * Powers the remove-from-wishlist endpoint.
     *
     * @param user The [User] who owns the wishlist entry.
     * @param gameId The unique identifier of the game to remove.
     */
    fun deleteByUserAndGameId(user: User, gameId: String)

    /**
     * Finds a wishlist entry for a specific game and user entity.
     *
     * @param user The [User] who owns the wishlist entry.
     * @param gameId The unique identifier of the game.
     * @return The matching [WishlistItem] if found, or `null` otherwise.
     */
    fun findByUserAndGameId(user: User, gameId: String): WishlistItem?

    /**
     * Finds a wishlist entry by user numeric identifier and game identifier.
     *
     * Used by wishlist toggle logic to determine whether an item should be inserted or removed.
     *
     * @param userId The database primary key of the user.
     * @param gameId The unique identifier of the game.
     * @return The matching [WishlistItem] if found, or `null` otherwise.
     */
    fun findByUserIdAndGameId(userId: Long, gameId: String): WishlistItem?

    /**
     * Deletes all wishlist entries belonging to the specified user.
     *
     * Used for bulk deletion when a user clears their entire wishlist or deletes their account.
     *
     * @param user The [User] whose wishlist items should be deleted.
     */
    fun deleteByUser(user: User)

    /**
     * Retrieves a deduplicated list of every game identifier currently saved in any user's wishlist across the platform.
     *
     * Used by the background game synchronization job to prioritize price and metadata updates
     * for community-tracked games.
     *
     * @return List of distinct game ID strings.
     */
    @Query("SELECT DISTINCT w.gameId FROM WishlistItem w")
    fun findAllDistinctGameIds(): List<String>

    /**
     * Retrieves only the game identifiers saved on a specific user's wishlist.
     *
     * Uses a lightweight projection to return string identifiers without loading entity instances into memory.
     *
     * @param userId The database primary key of the user.
     * @return List of game ID strings bookmarked by the user.
     */
    @Query("SELECT w.gameId FROM WishlistItem w WHERE w.user.id = :userId")
    fun findGameIdsByUserId(@Param("userId") userId: Long): List<String>
}
