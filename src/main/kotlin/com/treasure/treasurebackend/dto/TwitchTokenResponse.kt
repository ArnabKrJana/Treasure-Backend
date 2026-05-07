package com.treasure.treasurebackend.dto

import com.fasterxml.jackson.annotation.JsonProperty

data class TwitchTokenResponse(
    @JsonProperty("access_token") val accessToken: String,
    @JsonProperty("expires_in") val expiresIn: Long, // e.g., 4916631 seconds
    @JsonProperty("token_type") val tokenType: String
)