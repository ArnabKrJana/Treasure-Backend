package com.treasure.treasurebackend.dto.itadResponseDto

import com.fasterxml.jackson.annotation.JsonProperty


data class ItadOverviewResponseDto(
    @JsonProperty("prices") val prices: List<ItadOverviewPriceDto>
)

data class ItadOverviewPriceDto(
    @JsonProperty("id") val id: String,
    @JsonProperty("current") val current: ItadOverviewDealDto?, // Nullable if no active deal
    @JsonProperty("lowest") val lowest: ItadOverviewDealDto?    // Historical Low
)

data class ItadOverviewDealDto(
    @JsonProperty("shop") val shop: ItadShopDto,
    @JsonProperty("price") val price: ItadPriceDto,
    @JsonProperty("regular") val regular: ItadPriceDto,
    @JsonProperty("cut") val cut: Int,
    @JsonProperty("url") val url: String?, // The Redirect URL!
    @JsonProperty("timestamp") val timestamp: String?
)