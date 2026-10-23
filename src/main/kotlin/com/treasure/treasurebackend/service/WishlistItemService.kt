package com.treasure.treasurebackend.service

import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.entity.User

/**
 * Service contract managing personal user wishlists, item toggling,
 * cached deal pricing retrieval, and catalog self-healing.
 */
interface WishlistItemService {

    /**
     * Retrieves the identifiers of all games wishlisted by the specified user.
     *
     * @param user The [User] entity whose wishlist is being queried.
     * @return List of game ID strings saved in the user's wishlist.
     */
    suspend fun getWishlistGames(user: User): List<String>

    /**
     * Toggles the presence of a game in the user's wishlist.
     *
     * Removes the item if it already exists; otherwise, associates the game with the user.
     *
     * @param userId The database ID of the user.
     * @param gameId The unique identifier of the game to add or remove.
     * @return A status message indicating whether the item was added or removed.
     */
    suspend fun toggleWishlist(userId: Long, gameId: String): String

    /**
     * Retrieves cached price records for all games in the specified user's wishlist.
     *
     * Reads directly from Redis key-value cache (`wishlist:price:{gameId}`).
     *
     * @param userId The database ID of the user.
     * @return A map of game IDs to their cached JSON price payloads.
     */
    suspend fun getWishlistPrices(userId: Long): Map<String, String>

    /**
     * Retrieves fully hydrated [GameEntity] records for all games in the user's wishlist.
     *
     * Features automated catalog self-healing: if any wishlisted game is missing from the local
     * database ("ghost" entity), it generates placeholder entities, fetches/persists metadata,
     * and heals the catalog before returning the unified list.
     *
     * @param userId The database ID of the user.
     * @return List of populated [GameEntity] records for the user's wishlist.
     */
    suspend fun getDetailedWishlist(userId: Long): List<GameEntity>
}
