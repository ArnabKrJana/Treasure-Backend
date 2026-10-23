package com.treasure.treasurebackend.dto.itadResponseDto

import com.fasterxml.jackson.annotation.JsonProperty

/**
 * Data transfer object mapping game metadata and storefront associations from ITAD info endpoints.
 *
 * @property id The unique ITAD game identifier string.
 * @property title The official title of the game.
 * @property steamAppId The mapped numeric Steam Application ID, or null if unmapped.
 * @property assets [ItadAssetsDto] containing storefront banner and box art image URLs.
 * @property developers Collection of [ItadCompanyDto] entries representing game developers.
 * @property publishers Collection of [ItadCompanyDto] entries representing game publishers.
 */
data class ItadGameInfoDto(
    @JsonProperty("id") val id: String,
    @JsonProperty("title") val title: String,
    @JsonProperty("appid") val steamAppId: Int?,
    @JsonProperty("assets") val assets: ItadAssetsDto?,
    @JsonProperty("developers") val developers: List<ItadCompanyDto>?,
    @JsonProperty("publishers") val publishers: List<ItadCompanyDto>?
)

/**
 * Descriptor representing a company (developer or publisher) in ITAD.
 *
 * @property name The legal or trading name of the company.
 */
data class ItadCompanyDto(
    @JsonProperty("name") val name: String
)
