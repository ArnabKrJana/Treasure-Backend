package com.treasure.treasurebackend.client

import com.treasure.treasurebackend.dto.itadResponseDto.*
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.service.annotation.GetExchange
import org.springframework.web.service.annotation.PostExchange


interface ItadApiClient {

    @GetExchange("/deals/v2")
    fun getDeals(
        @RequestParam("country") country: String,
        @RequestParam("sort") sort: String,
        @RequestParam("shops", required = false) shops: String?,
        @RequestParam("limit") limit: Int,
        @RequestParam("offset") offset: Int
    ): ItadResponseDto

    @GetExchange("/games/info/v2")
    fun getInfo(
        @RequestParam("country") country: String,
        @RequestParam("id") gameId: String
    ): ItadGameInfoDto

    //    @PostExchange("/games/overview/v2")
//    fun getPriceOverview(
//        @RequestParam("country") country: String,
//        @RequestParam("shops") shops: List<Int>,
//        @RequestBody gameIds: List<String>
//    ): ItadOverviewPriceDto
    @PostExchange("/games/overview/v2")
    fun getPriceOverview(
        @RequestParam("country") country: String,
        @RequestParam("shops", required = false) shops: String?,
        @RequestBody gameIds: List<String>
    ): ItadOverviewResponseDto

    @GetExchange("/games/search/v1")
    fun searchGames(
        @RequestParam("title") query: String,
//        @RequestParam("limit") limit: Int = 20
    ): List<ItadSearchItemDto>
}