package com.treasure.treasurebackend.client

import com.treasure.treasurebackend.dto.TwitchTokenResponse
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.service.annotation.PostExchange

/**
 * Declarative HTTP interface for the Twitch OAuth2 token authorization service.
 *
 * Used to exchange client application credentials for an active application Bearer token
 * to access IGDB API resources.
 */
interface TwitchAuthClient {

    /**
     * Requests a Client Credentials access token from Twitch OAuth2 service.
     *
     * @param clientId The Twitch developer application Client ID.
     * @param clientSecret The Twitch developer application Client Secret.
     * @param grantType The OAuth2 grant type; defaults to `"client_credentials"`.
     * @return [TwitchTokenResponse] containing the access token, expiration lifespan, and token type.
     */
    @PostExchange("/token")
    fun getAccessToken(
        @RequestParam("client_id") clientId: String,
        @RequestParam("client_secret") clientSecret: String,
        @RequestParam("grant_type") grantType: String = "client_credentials"
    ): TwitchTokenResponse
}
