package com.treasure.treasurebackend.dto.itadResponseDto

import com.fasterxml.jackson.annotation.JsonProperty

/**
 * Root response model returned by the ITAD `/deals/v2` deals endpoint.
 *
 * @property nextOffset Next offset index for pagination, or null if no further pages exist.
 * @property hasMore Indicates whether additional matching deals remain available.
 * @property list Collection of [ItadDealItemDto] deal entries.
 */
data class ItadResponseDto(
    @JsonProperty("nextOffset") val nextOffset: Int?,
    @JsonProperty("hasMore") val hasMore: Boolean,
    @JsonProperty("list") val list: List<ItadDealItemDto>
)

/**
 * Individual deal item representing a discounted game on ITAD.
 *
 * @property id The unique ITAD game identifier.
 * @property title The official title of the game.
 * @property slug URL-friendly slug representation of the title, or null.
 * @property type Content type indicator (e.g., `"game"` or `"dlc"`), or null.
 * @property assets [ItadAssetsDto] containing artwork and thumbnail URLs.
 * @property deal [ItadDealDetailDto] containing pricing and store information.
 */
data class ItadDealItemDto(
    @JsonProperty("id") val id: String,
    @JsonProperty("title") val title: String,
    @JsonProperty("slug") val slug: String?,
    @JsonProperty("type") val type: String?,
    @JsonProperty("assets") val assets: ItadAssetsDto?,
    @JsonProperty("deal") val deal: ItadDealDetailDto
)

/**
 * Image and artwork URLs provided by ITAD.
 *
 * @property bannerUrl URL for the 400px wide landscape banner image, or null.
 * @property boxArt URL for the portrait box art image, or null.
 */
data class ItadAssetsDto(
    @JsonProperty("banner400") val bannerUrl: String?,
    @JsonProperty("boxart") val boxArt: String?
)

/**
 * Storefront pricing and discount specifics for an individual deal item.
 *
 * @property shop [ItadShopDto] descriptor for the storefront providing the deal.
 * @property price [ItadPriceDto] representing the current discounted price.
 * @property regular [ItadPriceDto] representing the standard retail price.
 * @property cut Discount cut percentage integer.
 * @property url Direct storefront link to purchase the deal.
 * @property platforms List of supported [ItadPlatformDto] operating systems, or null.
 */
data class ItadDealDetailDto(
    @JsonProperty("shop") val shop: ItadShopDto,
    @JsonProperty("price") val price: ItadPriceDto,
    @JsonProperty("regular") val regular: ItadPriceDto,
    @JsonProperty("cut") val cut: Int,
    @JsonProperty("url") val url: String,
    @JsonProperty("platforms") val platforms: List<ItadPlatformDto>?
)

/**
 * Descriptor identifying a digital game storefront in ITAD.
 *
 * @property id Unique numeric shop identifier.
 * @property name Display name of the shop (e.g., `"Steam"`).
 */
data class ItadShopDto(
    @JsonProperty("id") val id: Int,
    @JsonProperty("name") val name: String
)

/**
 * Monetary amount representation in ITAD responses.
 *
 * @property amount The numeric monetary value.
 */
data class ItadPriceDto(
    @JsonProperty("amount") val amount: Double
)

/**
 * Operating system platform descriptor in ITAD responses.
 *
 * @property id Numeric platform identifier (e.g., `1` for Windows, `2` for Mac, `3` for Linux).
 * @property name Display name of the platform (e.g., `"windows"`, `"mac"`, `"linux"`).
 */
data class ItadPlatformDto(
    @JsonProperty("id") val id: Int,
    @JsonProperty("name") val name: String
)
