package com.treasure.treasurebackend.dto.itadResponseDto

import com.fasterxml.jackson.annotation.JsonProperty


// 1. Root Response
data class ItadResponseDto(
    @JsonProperty("nextOffset") val nextOffset: Int?, //
    @JsonProperty("hasMore") val hasMore: Boolean,    //
    @JsonProperty("list") val list: List<ItadDealItemDto>
)

// 2. The Game Item (The objects inside "list")
data class ItadDealItemDto(
    @JsonProperty("id") val id: String,           //
    @JsonProperty("title") val title: String,     //
    @JsonProperty("slug") val slug: String?,       //
    @JsonProperty("type") val type: String?,       // "game" or "dlc"
    @JsonProperty("assets") val assets: ItadAssetsDto?, // Contains images
    @JsonProperty("deal") val deal: ItadDealDetailDto   // Contains price/shop info
)

// 3. Assets (Images)
data class ItadAssetsDto(
    // I selected banner400 as a good balance for a card thumbnail
    @JsonProperty("banner400") val bannerUrl: String?, //
    @JsonProperty("boxart") val boxArt: String?
)

// 4. Deal Details (The "deal" object)
data class ItadDealDetailDto(
    @JsonProperty("shop") val shop: ItadShopDto,
    @JsonProperty("price") val price: ItadPriceDto,      // Current Price
    @JsonProperty("regular") val regular: ItadPriceDto,  // Original Price
    @JsonProperty("cut") val cut: Int,                   // Discount %
    @JsonProperty("url") val url: String,                // Deal Link
    @JsonProperty("platforms") val platforms: List<ItadPlatformDto>?
)

// 5. Helper Objects
data class ItadShopDto(
    @JsonProperty("id") val id: Int,
    @JsonProperty("name") val name: String           //
)

data class ItadPriceDto(
    @JsonProperty("amount") val amount: Double       //
)

data class ItadPlatformDto(
    @JsonProperty("id") val id: Int,
    @JsonProperty("name") val name: String           //
)