package com.treasure.treasurebackend.controller

import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.service.WishlistItemService
import io.swagger.v3.oas.annotations.Parameter
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/users/wishlist")
class WishlistController(
    private val wishlistService: WishlistItemService
) {

    @GetMapping
    suspend fun getMyWishlist(
        @Parameter(hidden = true) @AuthenticationPrincipal principal: User
    ): ResponseEntity<List<String>> {
        val gameIds = wishlistService.getWishlistGames(principal)
        return ResponseEntity.ok(gameIds)
    }

    @PostMapping("/{gameId}")
    suspend fun toggleWishlist(
        @PathVariable gameId: String,
        @Parameter(hidden = true) @AuthenticationPrincipal principal: User
    ): ResponseEntity<String> {
        // Handoff to Service
        val resultMessage = wishlistService.toggleWishlist(principal.id, gameId)
        return ResponseEntity.ok(resultMessage)
    }

    @GetMapping("/prices")
    suspend fun getWishlistPrices(
        @Parameter(hidden = true) @AuthenticationPrincipal principal: User
    ): ResponseEntity<Map<String, String>> {
        // Handoff to Service
        val prices = wishlistService.getWishlistPrices(principal.id)
        return ResponseEntity.ok(prices)
    }

    @GetMapping("/detailed")
    suspend fun getDetailedWishlist(
        @Parameter(hidden = true) @AuthenticationPrincipal principal: User
    ): ResponseEntity<List<GameEntity>> {
        val games = wishlistService.getDetailedWishlist(principal.id)
        return ResponseEntity.ok(games)
    }
}