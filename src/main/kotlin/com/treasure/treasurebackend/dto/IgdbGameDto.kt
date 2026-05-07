package com.treasure.treasurebackend.dto

import com.fasterxml.jackson.annotation.JsonProperty
import com.treasure.treasurebackend.entity.GameEntity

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

data class IgdbImage(@JsonProperty("image_id") val imageId: String)
data class IgdbCategory(val name: String)
data class IgdbExternalGame(val uid: String, val category: Int)

// 2. The Refinery Extension Function (Maps IGDB -> Postgres Entity)
fun IgdbGameDto.toEntity(categoryName: String): GameEntity {
    // Extract the Steam ID if it exists
    val steamId = this.externalGames?.find { it.category == 1 }?.uid

    // Convert image IDs to full URLs
    val thumbnailUrl = this.cover?.imageId?.let { "https://images.igdb.com/igdb/image/upload/t_cover_big/$it.jpg" }
    val artworkUrls = this.artworks?.map { "https://images.igdb.com/igdb/image/upload/t_1080p/${it.imageId}.jpg" }

    return GameEntity(
        id = steamId ?: this.id, // Prefer Steam ID as the primary key if available
        title = this.name,
        thumbnail = thumbnailUrl,
        primaryStore = if (steamId != null) "Steam" else null,
        originalPrice = null, // We don't have this yet!
        currentPrice = null,  // We don't have this yet!
        discountPercent = null,
        expectedReleaseDate = this.firstReleaseDate,
        hypeScore = this.hypes,
        description = this.summary,
        developer = null,
        publisher = null,
        trailerUrl = null,
        screenshots = artworkUrls,
        genres = this.genres?.map { it.name },
        platforms = this.platforms?.map { it.name },
        systemRequirements = null,
        otherStores = null,
        category = categoryName
    )
}