package com.treasure.treasurebackend.service



import com.treasure.treasurebackend.entity.GameEntity
import org.springframework.data.domain.Page

interface GameService {

    // ========================================================================
    // 1. PAGINATION & BATCH FETCHING
    // ========================================================================

    /**
     * Fetches HOT_DEALS or LOWEST_PRICE from ITAD and saves to Postgres.
     */
    suspend fun getItadDealsPaged(category: String, page: Int, size: Int): Page<GameEntity>

    /**
     * Fetches deals from ITAD, strictly filters for a specific platform in-memory
     * (e.g., 2 for Mac, 3 for Linux), and saves them to Postgres under a dynamic category.
     */
    suspend fun getPlatformSpecificDealsPaged(page: Int, size: Int, platformId: Int): Page<GameEntity>

    /**
     * Fetches upcoming games from IGDB and saves under "ANTICIPATED".
     */
    suspend fun getIgdbAnticipatedPaged(page: Int, size: Int): Page<GameEntity>


    // ========================================================================
    // 2. SEARCH & ENRICHMENT
    // ========================================================================

    /**
     * Hits ITAD search, creates lightweight GameEntities (category = "SEARCH").
     */
    suspend fun searchGames(query: String): List<GameEntity>

    /**
     * The Master Orchestrator:
     * Triggers parallel ITAD and Steam API calls to fetch prices,
     * system requirements, and trailers on-demand when a user clicks a game.
     */
    suspend fun getEnrichedGameDetails(gameId: String): GameEntity


    // ========================================================================
    // 3. UTILITIES
    // ========================================================================

    /**
     * Cleans up the messy HTML tags from Steam's API before saving to Postgres.
     */
    fun cleanSteamHtml(html: String?): String?

    suspend fun mergeAndSaveGames(fetchedGames: List<GameEntity>): List<GameEntity>
}