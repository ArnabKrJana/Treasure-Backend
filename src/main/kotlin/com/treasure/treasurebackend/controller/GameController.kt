package com.treasure.treasurebackend.controller

import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.service.GameService
import org.springframework.data.domain.Page
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * REST controller providing public catalog endpoints for discovering video games,
 * browsing discounted deals, filtering platform-specific sales, searching titles,
 * and retrieving enriched game metadata.
 *
 * Utilizes Kotlin coroutines (`suspend`) for non-blocking asynchronous execution
 * across external provider APIs (IsThereAnyDeal, IGDB, Steam Storefront).
 *
 * @property gameService The core game domain service orchestrating external provider integration,
 *                       deal retrieval, caching, search querying, and entity aggregation.
 */
@RestController
@RequestMapping("/games")
class GameController(
    private val gameService: GameService
) {

    /**
     * Retrieves a paginated collection of discounted video game deals filtered by category.
     *
     * Queries external deal services (IsThereAnyDeal) or cached local representations
     * for active price reductions, matching the requested category criteria (e.g., `"HOT_DEALS"`).
     *
     * Postman Specification: `GET /api/v1/games/deals?category=HOT_DEALS&page=0&size=40`
     *
     * @param category The deals category or filter type (e.g., `"HOT_DEALS"`).
     * @param page Zero-based page index to retrieve; defaults to `0`.
     * @param size Number of records per page; defaults to `40`.
     * @return [ResponseEntity] containing a paginated [Page] of [GameEntity] items and HTTP status 200 (OK).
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
     * Retrieves a paginated list of highly anticipated upcoming video games.
     *
     * Queries the IGDB API to fetch upcoming releases ranked by hype score and release expectations.
     *
     * Postman Specification: `GET /api/v1/games/anticipated?page=0&size=10`
     *
     * @param page Zero-based page index to retrieve; defaults to `0`.
     * @param size Number of items to retrieve per page; defaults to `10`.
     * @return [ResponseEntity] containing a paginated [Page] of [GameEntity] instances and HTTP status 200 (OK).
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
     * Retrieves a paginated collection of game deals filtered by target operating system platform.
     *
     * Filters discounts applicable to designated platforms:
     * - Platform ID `2`: macOS
     * - Platform ID `3`: Linux
     *
     * Postman Specification: `GET /api/v1/games/platforms/{platformId}?page=0&size=40`
     *
     * @param platformId Numeric platform identifier representing the operating system target (e.g., `2` for Mac, `3` for Linux).
     * @param page Zero-based page index to retrieve; defaults to `0`.
     * @param size Number of records per page; defaults to `40`.
     * @return [ResponseEntity] containing a paginated [Page] of [GameEntity] instances matching the platform filter and HTTP status 200 (OK).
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
     * Performs a full-text search across the game catalog using a query keyword.
     *
     * Searches game titles across local databases and external provider indices to match games
     * by name or partial text.
     *
     * Postman Specification: `GET /api/v1/games/search?query=cyberpunk`
     *
     * @param query The search keyword or phrase supplied by the user.
     * @return [ResponseEntity] containing a [List] of matching [GameEntity] records and HTTP status 200 (OK).
     */
    @GetMapping("/search")
    suspend fun searchGames(
        @RequestParam query: String
    ): ResponseEntity<List<GameEntity>> {
        val results = gameService.searchGames(query)
        return ResponseEntity.ok(results)
    }

    /**
     * Retrieves fully aggregated, enriched details for a specific game.
     *
     * Acts as the master orchestrator endpoint, aggregating rich metadata across multiple external providers:
     * - Game summaries, release dates, screenshots, and ratings from IGDB.
     * - Hardware requirements (minimum & recommended specs) and storefront metadata from Steam.
     * - Real-time price comparisons and active deal information from IsThereAnyDeal (ITAD).
     *
     * Postman Specification: `GET /api/v1/games/{gameId}/details`
     *
     * @param gameId Unique identifier of the game (e.g., IGDB ID or internal slug).
     * @return [ResponseEntity] containing the aggregated [GameEntity] with enriched metadata and HTTP status 200 (OK).
     */
    @GetMapping("/{gameId}/details")
    suspend fun getGameDetails(
        @PathVariable gameId: String
    ): ResponseEntity<GameEntity> {
        val enrichedGame = gameService.getEnrichedGameDetails(gameId)
        return ResponseEntity.ok(enrichedGame)
    }
}
