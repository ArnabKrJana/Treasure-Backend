package com.treasure.treasurebackend.client

import com.treasure.treasurebackend.dto.itadResponseDto.ItadGameInfoDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadOverviewResponseDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadResponseDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadSearchItemDto
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.service.annotation.GetExchange
import org.springframework.web.service.annotation.PostExchange

/**
 * Declarative HTTP interface for the IsThereAnyDeal (ITAD) REST API.
 *
 * Exposes methods to query video game storefront deals, game information, storefront mappings,
 * real-time price overviews, and catalog searches.
 */
interface ItadApiClient {

    /**
     * Retrieves paginated game deals from ITAD matching country, sorting, and storefront filters.
     *
     * @param country Two-letter country code (e.g., `"IN"`).
     * @param sort Sorting parameter string (e.g., `"-hot"` or `"-cut"`).
     * @param shops Comma-separated list of shop numeric IDs (e.g., `"61,35,16"`), or null for all shops.
     * @param limit Number of deals to retrieve per request.
     * @param offset Zero-based offset index for pagination.
     * @return [ItadResponseDto] containing the list of matching deals and pagination metadata.
     */
    @GetExchange("/deals/v2")
    fun getDeals(
        @RequestParam("country") country: String,
        @RequestParam("sort") sort: String,
        @RequestParam("shops", required = false) shops: String?,
        @RequestParam("limit") limit: Int,
        @RequestParam("offset") offset: Int
    ): ItadResponseDto

    /**
     * Retrieves detailed information and storefront identifier mappings (such as Steam App ID) for a specific ITAD game ID.
     *
     * @param country Two-letter country code (e.g., `"IN"`).
     * @param gameId The unique ITAD game identifier.
     * @return [ItadGameInfoDto] containing title, slug, and storefront application mappings.
     */
    @GetExchange("/games/info/v2")
    fun getInfo(
        @RequestParam("country") country: String,
        @RequestParam("id") gameId: String
    ): ItadGameInfoDto

    /**
     * Retrieves real-time price overviews and active deal links for a batch of game IDs.
     *
     * @param country Two-letter country code (e.g., `"IN"`).
     * @param shops Optional comma-separated shop identifiers to filter storefront results.
     * @param gameIds Collection of ITAD game ID strings to query.
     * @return [ItadOverviewResponseDto] containing current and historical price data per requested game.
     */
    @PostExchange("/games/overview/v2")
    fun getPriceOverview(
        @RequestParam("country") country: String,
        @RequestParam("shops", required = false) shops: String?,
        @RequestBody gameIds: List<String>
    ): ItadOverviewResponseDto

    /**
     * Searches for video games by title query string.
     *
     * @param query Search query or game title string.
     * @return List of matching [ItadSearchItemDto] search result entries.
     */
    @GetExchange("/games/search/v1")
    fun searchGames(
        @RequestParam("title") query: String
    ): List<ItadSearchItemDto>
}
