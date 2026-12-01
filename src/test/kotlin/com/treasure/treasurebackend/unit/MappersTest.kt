package com.treasure.treasurebackend.unit

import com.treasure.treasurebackend.dto.IgdbCategory
import com.treasure.treasurebackend.dto.IgdbExternalGame
import com.treasure.treasurebackend.dto.IgdbGameDto
import com.treasure.treasurebackend.dto.IgdbImage
import com.treasure.treasurebackend.dto.itadResponseDto.ItadAssetsDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadDealDetailDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadDealItemDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadPlatformDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadPriceDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadSearchAssetsDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadSearchItemDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadShopDto
import com.treasure.treasurebackend.util.DealCategory
import com.treasure.treasurebackend.util.toEntity
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MappersTest {

    private fun sampleItadDeal(
        bannerUrl: String? = "https://cdn.example/banner.jpg",
        boxArt: String? = "https://cdn.example/boxart.jpg",
        assetsNull: Boolean = false,
        platforms: List<ItadPlatformDto>? = listOf(ItadPlatformDto(1, "windows"), ItadPlatformDto(3, "linux"))
    ) = ItadDealItemDto(
        id = "itad-123",
        title = "Hollow Knight",
        slug = "hollow-knight",
        type = "game",
        assets = if (assetsNull) null else ItadAssetsDto(bannerUrl = bannerUrl, boxArt = boxArt),
        deal = ItadDealDetailDto(
            shop = ItadShopDto(id = 61, name = "Steam"),
            price = ItadPriceDto(amount = 240.0),
            regular = ItadPriceDto(amount = 480.0),
            cut = 50,
            url = "https://store.steampowered.com/app/367520",
            platforms = platforms
        )
    )

    @Test
    fun `ItadDealItemDto toEntity maps pricing, store, platforms, category and prefers bannerUrl`() {
        val entity = sampleItadDeal().toEntity(DealCategory.HOT_DEALS)

        assertEquals("itad-123", entity.id)
        assertEquals("Hollow Knight", entity.title)
        assertEquals("https://cdn.example/banner.jpg", entity.thumbnail)
        assertEquals("Steam", entity.primaryStore)
        assertEquals(480.0, entity.originalPrice)
        assertEquals(240.0, entity.currentPrice)
        assertEquals(50, entity.discountPercent)
        assertEquals(listOf("windows", "linux"), entity.platforms)
        assertTrue(entity.categories.contains(DealCategory.HOT_DEALS))
        assertNull(entity.description)
    }

    @Test
    fun `ItadDealItemDto toEntity falls back to boxArt when bannerUrl is null and handles null assets`() {
        val withBoxArtOnly = sampleItadDeal(bannerUrl = null, boxArt = "https://cdn.example/box.jpg")
            .toEntity(DealCategory.LOWEST_PRICE)
        val withNoAssets = sampleItadDeal(assetsNull = true, platforms = null)
            .toEntity(DealCategory.LOWEST_PRICE)

        assertEquals("https://cdn.example/box.jpg", withBoxArtOnly.thumbnail)
        assertNull(withNoAssets.thumbnail)
        assertNull(withNoAssets.platforms)
    }

    @Test
    fun `ItadSearchItemDto toEntity assigns default pricing and SEARCH category`() {
        val dto = ItadSearchItemDto(
            id = "search-1",
            slug = "cyberpunk-2077",
            title = "Cyberpunk 2077",
            type = "game",
            assets = ItadSearchAssetsDto(bannerUrl = null, boxArt = "https://cdn.example/cp-box.jpg")
        )

        val entity = dto.toEntity()

        assertEquals("search-1", entity.id)
        assertEquals("Cyberpunk 2077", entity.title)
        assertEquals("https://cdn.example/cp-box.jpg", entity.thumbnail)
        assertEquals("Multiple", entity.primaryStore)
        assertEquals(0.0, entity.originalPrice)
        assertEquals(0.0, entity.currentPrice)
        assertEquals(0, entity.discountPercent)
        assertEquals(mutableSetOf(DealCategory.SEARCH), entity.categories)
    }

    @Test
    fun `IgdbGameDto toEntity extracts Steam UID when external category 1 exists`() {
        val dto = IgdbGameDto(
            id = "9999",
            name = "Silksong",
            summary = "Sequel to Hollow Knight",
            firstReleaseDate = 1800000000L,
            hypes = 450,
            cover = IgdbImage(imageId = "co123"),
            artworks = listOf(IgdbImage("art1"), IgdbImage(null), IgdbImage("art2")),
            genres = listOf(IgdbCategory("Metroidvania"), IgdbCategory(null)),
            platforms = listOf(IgdbCategory("PC (Microsoft Windows)")),
            externalGames = listOf(
                IgdbExternalGame(uid = "gog-77", category = 5),
                IgdbExternalGame(uid = "1030300", category = 1)
            )
        )

        val entity = dto.toEntity(DealCategory.MOST_ANTICIPATED)

        assertEquals("1030300", entity.id)
        assertEquals("Steam", entity.primaryStore)
        assertEquals("https://images.igdb.com/igdb/image/upload/t_cover_big/co123.jpg", entity.thumbnail)
        assertEquals(
            listOf(
                "https://images.igdb.com/igdb/image/upload/t_1080p/art1.jpg",
                "https://images.igdb.com/igdb/image/upload/t_1080p/art2.jpg"
            ),
            entity.screenshots
        )
        assertEquals(listOf("Metroidvania"), entity.genres)
        assertEquals(listOf("PC (Microsoft Windows)"), entity.platforms)
        assertEquals(450, entity.hypeScore)
        assertEquals(1800000000L, entity.expectedReleaseDate)
        assertTrue(entity.categories.contains(DealCategory.MOST_ANTICIPATED))
    }

    @Test
    fun `IgdbGameDto toEntity falls back to IGDB id and null primaryStore when no Steam UID exists`() {
        val dto = IgdbGameDto(
            id = "8888",
            name = "Indie Gem",
            summary = null,
            firstReleaseDate = null,
            hypes = null,
            cover = null,
            artworks = null,
            genres = null,
            platforms = null,
            externalGames = listOf(IgdbExternalGame(uid = "epic-1", category = 26))
        )

        val entity = dto.toEntity(DealCategory.MOST_ANTICIPATED)

        assertEquals("8888", entity.id)
        assertNull(entity.primaryStore)
        assertNull(entity.thumbnail)
        assertNull(entity.screenshots)
    }
}
