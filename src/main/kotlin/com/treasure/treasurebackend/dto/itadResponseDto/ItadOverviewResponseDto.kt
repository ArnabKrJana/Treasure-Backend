package com.treasure.treasurebackend.dto.itadResponseDto

import com.fasterxml.jackson.annotation.JsonProperty

/**
 * Top-level response model returned by the ITAD `/games/overview/v2` batch pricing endpoint.
 *
 * @property prices Collection of [ItadOverviewPriceDto] entries for each queried game ID.
 */
data class ItadOverviewResponseDto(
    @JsonProperty("prices") val prices: List<ItadOverviewPriceDto>
)

/**
 * Current and historical price snapshot for a specific game across monitored storefronts.
 *
 * @property id The ITAD game identifier.
 * @property current The active best deal details represented by [ItadOverviewDealDto], or null if no active deal exists.
 * @property lowest Historical lowest price deal details represented by [ItadOverviewDealDto], or null.
 */
data class ItadOverviewPriceDto(
    @JsonProperty("id") val id: String,
    @JsonProperty("current") val current: ItadOverviewDealDto?,
    @JsonProperty("lowest") val lowest: ItadOverviewDealDto?
)

/**
 * Detailed storefront deal pricing and storefront redirection link from ITAD.
 *
 * @property shop [ItadShopDto] descriptor for the storefront offering the deal.
 * @property price [ItadPriceDto] representing the active discounted price.
 * @property regular [ItadPriceDto] representing the baseline standard retail price.
 * @property cut Discount percentage cut (e.g., `50` for 50% off).
 * @property url Direct storefront redirection URL, or null if unavailable.
 * @property timestamp ISO 8601 timestamp string representing when the deal was recorded.
 */
data class ItadOverviewDealDto(
    @JsonProperty("shop") val shop: ItadShopDto,
    @JsonProperty("price") val price: ItadPriceDto,
    @JsonProperty("regular") val regular: ItadPriceDto,
    @JsonProperty("cut") val cut: Int,
    @JsonProperty("url") val url: String?,
    @JsonProperty("timestamp") val timestamp: String?
)
