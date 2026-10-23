package com.treasure.treasurebackend.util

import com.treasure.treasurebackend.dto.IgdbGameDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadDealItemDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadSearchItemDto
import com.treasure.treasurebackend.entity.GameEntity

/**
 * Maps an IsThereAnyDeal deal listing DTO ([ItadDealItemDto]) to a persistent [GameEntity].
 *
 * Populates core game attributes including pricing, shop name, discount percentage, promotional
 * thumbnails, and supported platforms, while initializing detailed fields (such as system requirements
 * and screenshots) as `null` pending subsequent Steam storefront enrichment.
 *
 * @receiver The [ItadDealItemDto] deal record retrieved from the ITAD API.
 * @param categoryName The [DealCategory] to classify this deal under (e.g., HOT_DEALS, LOWEST_PRICE).
 * @return A [GameEntity] ready for persistence or database merging.
 */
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
        categories = mutableSetOf(categoryName)
    )
}

/**
 * Maps an IsThereAnyDeal search candidate item DTO ([ItadSearchItemDto]) to a transient [GameEntity].
 *
 * Assigns fallback 0.0 pricing, default "Multiple" primary storefront designation, and tags
 * the entity with [DealCategory.SEARCH] for caching search query results.
 *
 * @receiver The [ItadSearchItemDto] search result item.
 * @return A [GameEntity] populated with search metadata and tagged with [DealCategory.SEARCH].
 */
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
        categories = mutableSetOf(DealCategory.SEARCH)
    )
}

/**
 * Maps an IGDB game data transfer object ([IgdbGameDto]) to a persistent [GameEntity].
 *
 * Extracts the Steam application identifier if available (external game category 1) to ensure
 * consistency with Steam metadata enrichment. Synthesizes high-resolution cover image and artwork
 * URLs using IGDB CDN image formatting templates, and preserves release dates and community hype metrics.
 *
 * @receiver The [IgdbGameDto] retrieved from the IGDB API.
 * @param categoryName The [DealCategory] to assign to this game (e.g., MOST_ANTICIPATED).
 * @return A [GameEntity] initialized with IGDB metadata and the specified category tag.
 */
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
        categories = mutableSetOf(categoryName)
    )
}
