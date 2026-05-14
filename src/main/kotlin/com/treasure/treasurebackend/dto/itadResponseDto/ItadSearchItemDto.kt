package com.treasure.treasurebackend.dto.itadResponseDto

import com.fasterxml.jackson.annotation.JsonProperty


data class ItadSearchItemDto(
    @JsonProperty("id") val id: String,
    @JsonProperty("slug") val slug: String?,
    @JsonProperty("title") val title: String,
    @JsonProperty("type") val type: String?, // "game" or "dlc"
    @JsonProperty("assets") val assets: ItadSearchAssetsDto?
)

data class ItadSearchAssetsDto(
    @JsonProperty("banner400") val bannerUrl: String?,
    @JsonProperty("boxart") val boxArt: String?
)