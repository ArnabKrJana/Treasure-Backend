package com.treasure.treasurebackend.util

data object Constants {
    // Base URLs
    const val GOOGLEAPI_SLASH_TOKEN_URL="https://oauth2.googleapis.com/token"
    const val GOOGLEAPI_SLASH_OAUTH2PLAYGROUND="https://developers.google.com/oauthplayground"
    const val ITAD_URL="https://api.isthereanydeal.com"
    const val STEAM_URL="https://store.steampowered.com/api"
    const val IGDB_BASE_URL = "https://api.igdb.com/v4"
    const val TWITCH_AUTH_URL = "https://id.twitch.tv/oauth2"
    const val GOOGLE_APIS_URL="https://www.googleapis.com"
    //Headers
    const val HEADER_CLIENT_ID = "Client-ID"
    const val HEADER_AUTHORIZATION = "Authorization"
    const val BEARER_PREFIX = "Bearer "
    // Redis Keys
    const val REDIS_TWITCH_TOKEN_KEY = "twitch:access_token"
}