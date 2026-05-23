package com.treasure.treasurebackend.dto.itadResponseDto

import com.fasterxml.jackson.annotation.JsonProperty

data class ItadSearchItemDto(
    @JsonProperty("id") val id: String = "",
    @JsonProperty("slug") val slug: String? = null,
    @JsonProperty("title") val title: String = "",
    @JsonProperty("type") val type: String? = null,
    @JsonProperty("assets") val assets: ItadSearchAssetsDto? = null
)

data class ItadSearchAssetsDto(
    @JsonProperty("banner400") val bannerUrl: String? = null,
    @JsonProperty("boxart") val boxArt: String? = null
)