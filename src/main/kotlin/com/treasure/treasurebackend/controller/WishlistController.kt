package com.treasure.treasurebackend.controller

import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.service.WishlistItemService
import io.swagger.v3.oas.annotations.Parameter
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * REST controller managing personal game wishlists for authenticated users.
 *
 * Provides endpoints to list saved game IDs, toggle wishlist membership for a title,
 * track current pricing/deals across saved games, and retrieve fully hydrated game models.
 * All operations are bound to the currently authenticated user resolved via [AuthenticationPrincipal].
 *
 * @property wishlistService The domain service handling wishlist persistence, item toggling,
 *                           and pricing aggregation for user wishlists.
 */
@RestController
@RequestMapping("/users/wishlist")
class WishlistController(
    private val wishlistService: WishlistItemService
) {

    /**
     * Retrieves the list of game identifiers currently contained in the authenticated user's wishlist.
     *
     * Queries the persistence layer for all active wishlist records associated with the current user.
     *
     * Endpoint Specification: `GET /api/v1/users/wishlist`
     *
     * @param principal The authenticated [User] entity making the request.
     * @return [ResponseEntity] containing a list of game ID strings and HTTP status 200 (OK).
     */
    @GetMapping
    suspend fun getMyWishlist(
        @Parameter(hidden = true) @AuthenticationPrincipal principal: User
    ): ResponseEntity<List<String>> {
        val gameIds = wishlistService.getWishlistGames(principal)
        return ResponseEntity.ok(gameIds)
    }

    /**
     * Toggles the presence of a game in the authenticated user's wishlist.
     *
     * If the specified game ID is already in the user's wishlist, it is removed;
     * if absent, a new wishlist item record is created.
     *
     * Endpoint Specification: `POST /api/v1/users/wishlist/{gameId}`
     *
     * @param gameId The unique identifier of the game to add or remove.
     * @param principal The authenticated [User] performing the toggle operation.
     * @return [ResponseEntity] containing a status message (e.g., added/removed confirmation) and HTTP status 200 (OK).
     */
    @PostMapping("/{gameId}")
    suspend fun toggleWishlist(
        @PathVariable gameId: String,
        @Parameter(hidden = true) @AuthenticationPrincipal principal: User
    ): ResponseEntity<String> {
        val resultMessage = wishlistService.toggleWishlist(principal.id, gameId)
        return ResponseEntity.ok(resultMessage)
    }

    /**
     * Retrieves current prices and discount information for all games in the authenticated user's wishlist.
     *
     * Queries external deal services or cached pricing data to map each wishlisted game ID to its
     * current best market price.
     *
     * Endpoint Specification: `GET /api/v1/users/wishlist/prices`
     *
     * @param principal The authenticated [User] whose wishlist prices are being queried.
     * @return [ResponseEntity] containing a key-value [Map] where keys are game IDs and values are formatted price strings, alongside HTTP status 200 (OK).
     */
    @GetMapping("/prices")
    suspend fun getWishlistPrices(
        @Parameter(hidden = true) @AuthenticationPrincipal principal: User
    ): ResponseEntity<Map<String, String>> {
        val prices = wishlistService.getWishlistPrices(principal.id)
        return ResponseEntity.ok(prices)
    }

    /**
     * Retrieves fully enriched [GameEntity] records for all games in the authenticated user's wishlist.
     *
     * Combines core wishlist associations with complete game metadata, screenshots, genres, and storefront
     * links for comprehensive client-side display.
     *
     * Endpoint Specification: `GET /api/v1/users/wishlist/detailed`
     *
     * @param principal The authenticated [User] requesting their detailed wishlist.
     * @return [ResponseEntity] containing a [List] of enriched [GameEntity] instances and HTTP status 200 (OK).
     */
    @GetMapping("/detailed")
    suspend fun getDetailedWishlist(
        @Parameter(hidden = true) @AuthenticationPrincipal principal: User
    ): ResponseEntity<List<GameEntity>> {
        val games = wishlistService.getDetailedWishlist(principal.id)
        return ResponseEntity.ok(games)
    }
}
