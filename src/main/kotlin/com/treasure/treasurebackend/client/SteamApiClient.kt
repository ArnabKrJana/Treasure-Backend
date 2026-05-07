package com.treasure.treasurebackend.client



import com.treasure.treasurebackend.dto.SteamAppResponse
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.service.annotation.GetExchange

interface SteamApiClient {

    // Matches: https://store.steampowered.com/api/appdetails?appids=632470&cc=in
    @GetExchange("/appdetails")
    fun getExtraData(
        @RequestParam("appids") appId: String, // String works best here
        @RequestParam("cc") country: String = "in"
    ): Map<String, SteamAppResponse>
}