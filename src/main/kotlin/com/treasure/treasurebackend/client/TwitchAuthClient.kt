package com.treasure.treasurebackend.client

import com.treasure.treasurebackend.dto.TwitchTokenResponse
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.service.annotation.PostExchange

interface TwitchAuthClient {
    @PostExchange("/token")
    fun getAccessToken(
        @RequestParam("client_id") clientId: String,
        @RequestParam("client_secret") clientSecret: String,
        @RequestParam("grant_type") grantType: String = "client_credentials"
    ): TwitchTokenResponse
}

