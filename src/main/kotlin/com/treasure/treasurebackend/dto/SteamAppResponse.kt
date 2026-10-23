package com.treasure.treasurebackend.dto

import com.fasterxml.jackson.annotation.JsonProperty
import tools.jackson.databind.annotation.JsonDeserialize

/**
 * Top-level response wrapper returned by the Steam Storefront API for an application query.
 *
 * @property success Indicates whether the Steam API call resolved application data successfully.
 * @property data The [SteamGameDataDto] application details payload, or null if unresolvable.
 */
data class SteamAppResponse(
    @JsonProperty("success") val success: Boolean,
    @JsonProperty("data") val data: SteamGameDataDto?
)

/**
 * Detailed application specifications, storefront media, requirements, and metadata from Steam.
 *
 * @property name Title of the application.
 * @property descriptionHtml Detailed HTML description from the Steam store page, or null.
 * @property shortDescription Synopsis or short description string, or null.
 * @property requiredAge Required minimum player age string (e.g., `"18"` or `"0"`), or null.
 * @property developers List of developer studio names, or null.
 * @property publishers List of publisher entity names, or null.
 * @property headerImage URL to the primary banner/header image, or null.
 * @property screenshots Collection of [SteamScreenshotDto] instances, or null.
 * @property movies Collection of [SteamMovieDto] video trailers, or null.
 * @property pcRequirements PC minimum and recommended system requirements parsed via [SteamRequirementsDeserializer].
 * @property macRequirements macOS system requirements parsed via [SteamRequirementsDeserializer].
 * @property linuxRequirements Linux system requirements parsed via [SteamRequirementsDeserializer].
 * @property releaseDate [SteamReleaseDateDto] representing the storefront release date.
 * @property platforms [SteamPlatformsDto] indicating supported operating systems.
 * @property genres Collection of [SteamGenreDto] genre descriptors, or null.
 */
data class SteamGameDataDto(
    @JsonProperty("name") val name: String,
    @JsonProperty("detailed_description") val descriptionHtml: String?,
    @JsonProperty("short_description") val shortDescription: String?,
    @JsonProperty("required_age") val requiredAge: String?,
    @JsonProperty("developers") val developers: List<String>?,
    @JsonProperty("publishers") val publishers: List<String>?,
    @JsonProperty("header_image") val headerImage: String?,
    @JsonProperty("screenshots") val screenshots: List<SteamScreenshotDto>?,
    @JsonProperty("movies") val movies: List<SteamMovieDto>?,

    @JsonDeserialize(using = SteamRequirementsDeserializer::class)
    @JsonProperty("pc_requirements") val pcRequirements: SteamRequirementsDto?,

    @JsonDeserialize(using = SteamRequirementsDeserializer::class)
    @JsonProperty("mac_requirements") val macRequirements: SteamRequirementsDto?,

    @JsonDeserialize(using = SteamRequirementsDeserializer::class)
    @JsonProperty("linux_requirements") val linuxRequirements: SteamRequirementsDto?,

    @JsonProperty("release_date") val releaseDate: SteamReleaseDateDto?,
    @JsonProperty("platforms") val platforms: SteamPlatformsDto?,
    @JsonProperty("genres") val genres: List<SteamGenreDto>?
)

/**
 * System hardware specification requirements text.
 *
 * @property minimum Raw HTML string defining minimum hardware requirements.
 * @property recommended Raw HTML string defining recommended hardware specifications.
 */
data class SteamRequirementsDto(
    val minimum: String?,
    val recommended: String?
)

/**
 * URLs for a storefront screenshot.
 *
 * @property thumbnail Thumbnail resolution image URL.
 * @property full Full-size high-resolution image URL.
 */
data class SteamScreenshotDto(
    @JsonProperty("path_thumbnail") val thumbnail: String?,
    @JsonProperty("path_full") val full: String?
)

/**
 * Video trailer specifications and stream sources from Steam.
 *
 * @property name Title of the movie or video trailer.
 * @property highlight Whether the video is flagged as a primary storefront highlight.
 * @property mp4 Progressive download MP4 sources in SD and HD resolutions.
 * @property webm Progressive download WebM sources in SD and HD resolutions.
 * @property hlsUrl HTTP Live Streaming (HLS) playlist URL (.m3u8).
 * @property dashUrl Dynamic Adaptive Streaming over HTTP (DASH) manifest URL (.mpd).
 */
data class SteamMovieDto(
    @JsonProperty("name") val name: String?,
    @JsonProperty("highlight") val highlight: Boolean?,
    @JsonProperty("mp4") val mp4: SteamMovieSourceDto?,
    @JsonProperty("webm") val webm: SteamMovieSourceDto?,
    @JsonProperty("hls_h264") val hlsUrl: String?,
    @JsonProperty("dash_h264") val dashUrl: String?
)

/**
 * Resolution-specific video URLs.
 *
 * @property sd Standard definition (480p) video stream URL.
 * @property hd High definition (max) video stream URL.
 */
data class SteamMovieSourceDto(
    @JsonProperty("480") val sd: String?,
    @JsonProperty("max") val hd: String?
)

/**
 * Formatted release date descriptor.
 *
 * @property date Human-readable release date string (e.g., `"10 Dec, 2020"`).
 */
data class SteamReleaseDateDto(
    @JsonProperty("date") val date: String?
)

/**
 * Flags indicating platform operating system compatibility on Steam.
 *
 * @property windows Whether Windows is supported.
 * @property mac Whether macOS is supported.
 * @property linux Whether Linux/SteamOS is supported.
 */
data class SteamPlatformsDto(
    @JsonProperty("windows") val windows: Boolean,
    @JsonProperty("mac") val mac: Boolean,
    @JsonProperty("linux") val linux: Boolean
)

/**
 * Category descriptor representing a Steam genre.
 *
 * @property description Name of the genre (e.g., `"Action"`, `"Indie"`).
 */
data class SteamGenreDto(
    @JsonProperty("description") val description: String?
)
