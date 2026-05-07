package com.treasure.treasurebackend.client

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient

@Service
class IgdbClient(
    @Value("\${twitch.client-id}") private val clientId: String,
    // Note: We will eventually want a TokenService to auto-refresh this,
    // but we can inject a hardcoded one for testing right now.
    @Value("\${twitch.access-token}") private val accessToken: String
) {

    private val restClient = RestClient.builder()
        .baseUrl("https://api.igdb.com/v4")
        .defaultHeader("Client-ID", clientId)
        .defaultHeader("Authorization", "Bearer $accessToken")
        .defaultHeader("Accept", "application/json")
        .build()

    fun fetchMostAnticipated(offset: Int, limit: Int): String {
        // The exact Apicalypse query we perfected in Postman
        // We dynamically inject the UNIX timestamp, offset, and limit
        val currentUnixTime = System.currentTimeMillis() / 1000

        val apicalypseQuery = """
            fields name, cover.image_id, artworks.image_id, first_release_date, hypes, summary, genres.name, platforms.name;
            where first_release_date > $currentUnixTime & game_type = 0 & platforms = (6);
            sort hypes desc;
            limit $limit;
            offset $offset;
        """.trimIndent()

        return restClient.post()
            .uri("/games")
            .body(apicalypseQuery) // Apicalypse goes directly in the raw body!
            .retrieve()
            .body(String::class.java)
            ?: throw RuntimeException("Failed to fetch from IGDB")
    }
}