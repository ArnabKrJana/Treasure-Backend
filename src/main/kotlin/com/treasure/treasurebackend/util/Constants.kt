package com.treasure.treasurebackend.util

/**
 * Global constant definitions used across the Treasure Backend application.
 *
 * Centralizes base URLs for third-party web APIs (Google, IsThereAnyDeal, Steam, IGDB, Twitch),
 * standard HTTP header name identifiers, Bearer token prefixes, and Redis cache keys.
 */
data object Constants {

    /**
     * Endpoint URL for Google OAuth 2.0 token exchange and refresh operations.
     */
    const val GOOGLEAPI_SLASH_TOKEN_URL = "https://oauth2.googleapis.com/token"

    /**
     * Redirect URI used by Google OAuth 2.0 Playground during developer testing.
     */
    const val GOOGLEAPI_SLASH_OAUTH2PLAYGROUND = "https://developers.google.com/oauthplayground"

    /**
     * Base URL for the IsThereAnyDeal (ITAD) REST API.
     */
    const val ITAD_URL = "https://api.isthereanydeal.com"

    /**
     * Base URL for the Steam Storefront Web API.
     */
    const val STEAM_URL = "https://store.steampowered.com/api"

    /**
     * Base URL for the Internet Game Database (IGDB) v4 API.
     */
    const val IGDB_BASE_URL = "https://api.igdb.com/v4"

    /**
     * Base URL for Twitch OAuth2 token issuance and client credential authorization.
     */
    const val TWITCH_AUTH_URL = "https://id.twitch.tv/oauth2"

    /**
     * Base URL for Google REST APIs (Drive, UserInfo, etc.).
     */
    const val GOOGLE_APIS_URL = "https://www.googleapis.com"

    /**
     * Standard HTTP Client-ID header name required by Twitch/IGDB API requests.
     */
    const val HEADER_CLIENT_ID = "Client-ID"

    /**
     * Standard HTTP Authorization header name.
     */
    const val HEADER_AUTHORIZATION = "Authorization"

    /**
     * Prefix string prepended to Bearer access tokens in HTTP Authorization headers.
     */
    const val BEARER_PREFIX = "Bearer "

    /**
     * Redis cache key under which active Twitch app access tokens are stored.
     */
    const val REDIS_TWITCH_TOKEN_KEY = "twitch:access_token"
}
