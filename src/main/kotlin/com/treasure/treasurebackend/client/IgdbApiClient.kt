package com.treasure.treasurebackend.client

import com.treasure.treasurebackend.dto.IgdbCountDto
import com.treasure.treasurebackend.dto.IgdbGameDto
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.service.annotation.PostExchange

/**
 * Declarative HTTP interface for the IGDB (Internet Game Database) API.
 *
 * Facilitates querying video game metadata, release schedules, cover art, and hype metrics
 * using IGDB's Apicalypse query syntax.
 */
interface IgdbApiClient {

    /**
     * Queries video games from IGDB matching the provided Apicalypse query string.
     *
     * @param apicalypseQuery The Apicalypse query specifying fields, filters, sorting, and pagination.
     * @return List of deserialized [IgdbGameDto] records.
     */
    @PostExchange("/games")
    fun fetchGames(@RequestBody apicalypseQuery: String): List<IgdbGameDto>

    /**
     * Queries the total number of games matching the provided Apicalypse filter criteria.
     *
     * @param apicalypseQuery The Apicalypse query string specifying filter conditions.
     * @return [IgdbCountDto] containing the total count of matching games.
     */
    @PostExchange("/games/count")
    fun fetchGamesCount(@RequestBody apicalypseQuery: String): IgdbCountDto
}
