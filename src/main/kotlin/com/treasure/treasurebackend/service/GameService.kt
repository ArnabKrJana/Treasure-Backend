package com.treasure.treasurebackend.service

import com.treasure.treasurebackend.entity.GameEntity
import org.springframework.data.domain.Page

/**
 * Service contract orchestrating game catalog operations, external deal ingestion (ITAD),
 * upcoming game releases (IGDB), metadata enrichment (Steam Storefront), search querying,
 * and concurrency-safe catalog persistence.
 */
interface GameService {

    /**
     * Fetches paginated game deals from IsThereAnyDeal (ITAD) matching the requested category
     * (e.g., `HOT_DEALS` or `LOWEST_PRICE`) and persists/merges them into PostgreSQL.
     *
     * @param category The deals category string (e.g., "HOT_DEALS", "LOWEST_PRICE").
     * @param page Zero-based page index.
     * @param size Number of items per page.
     * @return Paginated [Page] of [GameEntity] records.
     */
    suspend fun getItadDealsPaged(category: String, page: Int, size: Int): Page<GameEntity>

    /**
     * Fetches deals from ITAD, strictly filters in-memory for a designated platform ID
     * (e.g., `2` for macOS, `3` for Linux), and persists them to PostgreSQL under platform categories.
     *
     * @param page Zero-based page index.
     * @param size Number of items per page.
     * @param platformId Numeric operating system platform identifier (2 = Mac, 3 = Linux).
     * @return Paginated [Page] of [GameEntity] records compatible with the platform.
     */
    suspend fun getPlatformSpecificDealsPaged(page: Int, size: Int, platformId: Int): Page<GameEntity>

    /**
     * Fetches upcoming games from the IGDB API and persists them under the `MOST_ANTICIPATED` category.
     *
     * @param page Zero-based page index.
     * @param size Number of items per page.
     * @return Paginated [Page] of [GameEntity] records sorted by hype score and release expectations.
     */
    suspend fun getIgdbAnticipatedPaged(page: Int, size: Int): Page<GameEntity>

    /**
     * Executes a keyword-based search against ITAD to find games matching the query.
     *
     * @param query Search keywords or title query.
     * @return List of matching [GameEntity] records.
     */
    suspend fun searchGames(query: String): List<GameEntity>

    /**
     * Master Orchestrator:
     * Triggers parallel ITAD and Steam API calls on-demand to enrich game details with
     * descriptions, system requirements, store deals, screenshots, and trailers.
     *
     * @param gameId Unique identifier of the game.
     * @return Fully enriched [GameEntity] record.
     */
    suspend fun getEnrichedGameDetails(gameId: String): GameEntity

    /**
     * Sanitizes raw HTML strings from Steam API descriptions, stripping markup tags and decoding HTML entities.
     *
     * @param html Raw HTML string from Steam Storefront.
     * @return Cleaned plain text string, or null if input was null/blank.
     */
    fun cleanSteamHtml(html: String?): String?

    /**
     * Safely merges a list of newly fetched game entities with existing database records,
     * preserving already-enriched metadata fields and preventing concurrent write anomalies.
     *
     * @param fetchedGames Collection of [GameEntity] instances to merge and persist.
     * @return Persisted list of [GameEntity] instances.
     */
    suspend fun mergeAndSaveGames(fetchedGames: List<GameEntity>): List<GameEntity>
}
