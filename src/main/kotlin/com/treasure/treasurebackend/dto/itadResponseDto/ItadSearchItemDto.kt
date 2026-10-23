package com.treasure.treasurebackend.dto.itadResponseDto

import com.fasterxml.jackson.annotation.JsonProperty

/**
 * Data transfer model representing a single search result item from the ITAD search endpoint.
 *
 * @property id The unique ITAD game identifier.
 * @property slug URL-safe title slug, or null.
 * @property title The official game title.
 * @property type Content type classification (e.g., `"game"` or `"dlc"`), or null.
 * @property assets [ItadSearchAssetsDto] containing thumbnail and banner URLs, or null.
 */
data class ItadSearchItemDto(
    @JsonProperty("id") val id: String = "",
    @JsonProperty("slug") val slug: String? = null,
    @JsonProperty("title") val title: String = "",
    @JsonProperty("type") val type: String? = null,
    @JsonProperty("assets") val assets: ItadSearchAssetsDto? = null
)

/**
 * Image assets associated with an ITAD search result item.
 *
 * @property bannerUrl URL of the 400px wide landscape banner, or null.
 * @property boxArt URL of the portrait box art image, or null.
 */
data class ItadSearchAssetsDto(
    @JsonProperty("banner400") val bannerUrl: String? = null,
    @JsonProperty("boxart") val boxArt: String? = null
)
