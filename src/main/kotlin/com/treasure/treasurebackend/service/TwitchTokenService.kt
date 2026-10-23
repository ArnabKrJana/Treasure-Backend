package com.treasure.treasurebackend.service

/**
 * Service contract responsible for obtaining and caching valid OAuth2 Client Credentials
 * access tokens for Twitch and IGDB API authorization.
 */
interface TwitchTokenService {

    /**
     * Retrieves an active, valid Bearer access token for Twitch/IGDB API requests.
     *
     * Returns the token from Redis cache if available and not nearing expiration;
     * otherwise, requests a new token from Twitch OAuth2 services and caches it.
     *
     * @return The valid OAuth2 Bearer token string.
     */
    fun getValidAccessToken(): String
}
