package com.treasure.treasurebackend.controller


import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.service.GameService
import org.springframework.data.domain.Page
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/games")
class GameController(
    private val gameService: GameService
) {

    /**
     * Postman Spec: GET /api/v1/games/deals?category=HOT_DEALS&page=0&size=40
     */
    @GetMapping("/deals")
    suspend fun getDeals(
        @RequestParam category: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "40") size: Int
    ): ResponseEntity<Page<GameEntity>> {
        val deals = gameService.getItadDealsPaged(category, page, size)
        return ResponseEntity.ok(deals)
    }

    /**
     * Postman Spec: GET /api/v1/games/anticipated?page=0&size=10
     */
    @GetMapping("/anticipated")
    suspend fun getAnticipatedGames(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "10") size: Int
    ): ResponseEntity<Page<GameEntity>> {
        val games = gameService.getIgdbAnticipatedPaged(page, size)
        return ResponseEntity.ok(games)
    }

    /**
     * Postman Spec: GET /api/v1/games/platforms/{platformId}?page=0&size=40
     * platformId: 2 = Mac, 3 = Linux
     */
    @GetMapping("/platforms/{platformId}")
    suspend fun getPlatformDeals(
        @PathVariable platformId: Int,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "40") size: Int
    ): ResponseEntity<Page<GameEntity>> {
        val games = gameService.getPlatformSpecificDealsPaged(page, size, platformId)
        return ResponseEntity.ok(games)
    }

    /**
     * Postman Spec: GET /api/v1/games/search?query=cyberpunk
     */
    @GetMapping("/search")
    suspend fun searchGames(
        @RequestParam query: String
    ): ResponseEntity<List<GameEntity>> {
        val results = gameService.searchGames(query)
        return ResponseEntity.ok(results)
    }

    /**
     * Postman Spec: GET /api/v1/games/{gameId}/details
     * The Master Orchestrator endpoint!
     */
    @GetMapping("/{gameId}/details")
    suspend fun getGameDetails(
        @PathVariable gameId: String
    ): ResponseEntity<GameEntity> {
        val enrichedGame = gameService.getEnrichedGameDetails(gameId)
        return ResponseEntity.ok(enrichedGame)
    }
}