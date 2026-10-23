package com.treasure.treasurebackend.dto

import com.fasterxml.jackson.annotation.JsonProperty

/**
 * Response model received from the Twitch OAuth2 client credentials endpoint.
 *
 * @property accessToken The OAuth2 Bearer token string to authorize IGDB API requests.
 * @property expiresIn The token validity duration in seconds (e.g., `4916631`).
 * @property tokenType The authorization token type scheme (e.g., `"bearer"`).
 */
data class TwitchTokenResponse(
    @JsonProperty("access_token") val accessToken: String,
    @JsonProperty("expires_in") val expiresIn: Long,
    @JsonProperty("token_type") val tokenType: String
)
