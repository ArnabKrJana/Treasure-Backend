package com.treasure.treasurebackend.dto

import com.fasterxml.jackson.annotation.JsonProperty

// 1. Catch the raw IGDB JSON
data class IgdbGameDto(
    val id: String,
    val name: String,
    val summary: String?,
    @JsonProperty("first_release_date") val firstReleaseDate: Long?,
    val hypes: Int?,
    val cover: IgdbImage?,
    val artworks: List<IgdbImage>?,
    val genres: List<IgdbCategory>?,
    val platforms: List<IgdbCategory>?,
    @JsonProperty("external_games") val externalGames: List<IgdbExternalGame>?
)

data class IgdbImage(@JsonProperty("image_id") val imageId: String? = null)
data class IgdbCategory(val name: String? = null)
data class IgdbExternalGame(val uid: String, val category: Int?=null)

data class IgdbCountDto(
    @JsonProperty("count") val count: Long
)

