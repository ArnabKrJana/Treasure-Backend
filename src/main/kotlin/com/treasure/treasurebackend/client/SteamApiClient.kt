package com.treasure.treasurebackend.client

import com.treasure.treasurebackend.dto.SteamAppResponse
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.service.annotation.GetExchange

/**
 * Declarative HTTP interface for the Steam Storefront Web API.
 *
 * Fetches application specifications, hardware requirements, screenshots, trailers,
 * and storefront metadata by Steam application identifier.
 */
interface SteamApiClient {

    /**
     * Retrieves application details and media specifications for a designated Steam App ID.
     *
     * @param appId The Steam numeric application identifier represented as a string.
     * @param country Two-letter country code for regional pricing/data localization; defaults to `"in"`.
     * @return Map where the key is the string [appId] and the value is the corresponding [SteamAppResponse].
     */
    @GetExchange("/appdetails")
    fun getExtraData(
        @RequestParam("appids") appId: String,
        @RequestParam("cc") country: String = "in"
    ): Map<String, SteamAppResponse>
}
