package com.treasure.treasurebackend.dto

import com.fasterxml.jackson.annotation.JsonProperty

/**
 * Data transfer object mapping raw video game metadata from the IGDB API.
 *
 * @property id Unique IGDB identifier for the game.
 * @property name Title of the game.
 * @property summary Brief synopsis or overview of the game, or null if unavailable.
 * @property firstReleaseDate Initial release timestamp represented in Unix epoch seconds, or null.
 * @property hypes Number of followers or anticipation hype points recorded on IGDB, or null.
 * @property cover [IgdbImage] descriptor containing the primary cover artwork ID.
 * @property artworks List of [IgdbImage] descriptors for supplementary game artwork.
 * @property genres List of associated [IgdbCategory] genre records.
 * @property platforms List of supported [IgdbCategory] gaming platforms.
 * @property externalGames List of external storefront links and IDs (e.g. Steam UID).
 */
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

/**
 * Descriptor mapping an IGDB image resource identifier.
 *
 * @property imageId The image identifier string used to construct CDN URLs (e.g., `"co1r0c"`).
 */
data class IgdbImage(
    @JsonProperty("image_id") val imageId: String? = null
)

/**
 * Generic categorization descriptor used for IGDB genres, themes, and platforms.
 *
 * @property name The display name of the category (e.g., `"Role-playing (RPG)"` or `"PC (Microsoft Windows)"`).
 */
data class IgdbCategory(
    val name: String? = null
)

/**
 * Descriptor mapping an external service association from IGDB.
 *
 * @property uid The external platform identifier (e.g., Steam application ID).
 * @property category Numeric category code indicating the external service type (e.g., `1` for Steam).
 */
data class IgdbExternalGame(
    val uid: String,
    val category: Int? = null
)

/**
 * Response model mapping the total record count from IGDB `/games/count` endpoint.
 *
 * @property count Total number of games matching the query filter.
 */
data class IgdbCountDto(
    @JsonProperty("count") val count: Long
)
