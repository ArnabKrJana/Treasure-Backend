package com.treasure.treasurebackend.util

import com.treasure.treasurebackend.dto.IgdbGameDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadDealItemDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadSearchItemDto
import com.treasure.treasurebackend.entity.GameEntity

// 1. ITAD Deals Mapper
fun ItadDealItemDto.toEntity(categoryName: DealCategory): GameEntity {
    return GameEntity(
        id = this.id,
        title = this.title,
        thumbnail = this.assets?.bannerUrl ?: this.assets?.boxArt,
        primaryStore = this.deal.shop.name,
        originalPrice = this.deal.regular.amount,
        currentPrice = this.deal.price.amount,
        discountPercent = this.deal.cut,
        upVotes = null,
        upVoteColor = null,
        expectedReleaseDate = null,
        hypeScore = null,
        description = null,
        developer = null,
        publisher = null,
        franchise = null,
        releaseDate = null,
        maturityRating = null,
        trailerUrl = null,
        screenshots = null,
        genres = null,
        platforms = this.deal.platforms?.mapNotNull { it.name },
        systemRequirements = null,
        otherStores = null,
        // Wrap the single category in a Set
        categories = mutableSetOf(categoryName)
    )
}

// 2. ITAD Search Mapper
fun ItadSearchItemDto.toEntity(): GameEntity {
    return GameEntity(
        id = this.id,
        title = this.title,
        thumbnail = this.assets?.bannerUrl ?: this.assets?.boxArt,
        primaryStore = "Multiple",
        originalPrice = 0.0,
        currentPrice = 0.0,
        discountPercent = 0,
        upVotes = null,
        upVoteColor = null,
        expectedReleaseDate = null,
        hypeScore = null,
        description = null,
        developer = null,
        publisher = null,
        franchise = null,
        releaseDate = null,
        maturityRating = null,
        trailerUrl = null,
        screenshots = null,
        genres = null,
        platforms = null,
        systemRequirements = null,
        otherStores = null,
        // Hardcode the SEARCH tag into a Set
        categories = mutableSetOf(DealCategory.SEARCH),
    )
}

// 3. IGDB Mapper
fun IgdbGameDto.toEntity(categoryName: DealCategory): GameEntity {
    val steamId = this.externalGames?.find { it.category == 1 }?.uid

    val thumbnailUrl = this.cover?.imageId?.let { "https://images.igdb.com/igdb/image/upload/t_cover_big/$it.jpg" }
    val artworkUrls = this.artworks?.mapNotNull {
        it.imageId?.let { id -> "https://images.igdb.com/igdb/image/upload/t_1080p/$id.jpg" }
    }

    return GameEntity(
        id = steamId ?: this.id.toString(),
        title = this.name,
        thumbnail = thumbnailUrl,
        primaryStore = if (steamId != null) "Steam" else null,
        originalPrice = null,
        currentPrice = null,
        discountPercent = null,
        upVotes = null,
        upVoteColor = null,
        expectedReleaseDate = this.firstReleaseDate,
        hypeScore = this.hypes,
        description = this.summary,
        developer = null,
        publisher = null,
        franchise = null,
        releaseDate = null,
        maturityRating = null,
        trailerUrl = null,
        screenshots = artworkUrls,
        genres = this.genres?.mapNotNull { it.name },
        platforms = this.platforms?.mapNotNull { it.name },
        systemRequirements = null,
        otherStores = null,
        // Wrap the single category in a Set
        categories = mutableSetOf(categoryName),
    )
}