package com.treasure.treasurebackend.dto

import com.fasterxml.jackson.annotation.JsonProperty
import tools.jackson.databind.annotation.JsonDeserialize


// Wrapper for the specific app ID object
data class SteamAppResponse(
    @JsonProperty("success") val success: Boolean,
    @JsonProperty("data") val data: SteamGameDataDto?
)

data class SteamGameDataDto(
    @JsonProperty("name") val name: String,
    @JsonProperty("detailed_description") val descriptionHtml: String?,
    @JsonProperty("short_description") val shortDescription: String?,
    @JsonProperty("required_age") val requiredAge: String?,
    @JsonProperty("developers") val developers: List<String>?,
    @JsonProperty("publishers") val publishers: List<String>?,

    // --- MEDIA ---
    @JsonProperty("header_image") val headerImage: String?,
    @JsonProperty("screenshots") val screenshots: List<SteamScreenshotDto>?,
    @JsonProperty("movies") val movies: List<SteamMovieDto>?,

    // --- REQUIREMENTS (Attached directly to our Custom Deserializer!) ---
    
//    @JsonProperty("pc_requirements") val pcRequirements: SteamRequirementsDto?,
//
//
//    @JsonProperty("mac_requirements") val macRequirements: SteamRequirementsDto?,
//
//
//    @JsonProperty("linux_requirements") val linuxRequirements: SteamRequirementsDto?,

    @JsonDeserialize(using = SteamRequirementsDeserializer::class)
    @JsonProperty("pc_requirements") val pcRequirements: SteamRequirementsDto?,

    @JsonDeserialize(using = SteamRequirementsDeserializer::class)
    @JsonProperty("mac_requirements") val macRequirements: SteamRequirementsDto?,

    @JsonDeserialize(using = SteamRequirementsDeserializer::class)
    @JsonProperty("linux_requirements") val linuxRequirements: SteamRequirementsDto?,

    // --- METADATA ---
    @JsonProperty("release_date") val releaseDate: SteamReleaseDateDto?,
    @JsonProperty("platforms") val platforms: SteamPlatformsDto?,
    @JsonProperty("genres") val genres: List<SteamGenreDto>?
)

data class SteamRequirementsDto(
    val minimum: String?,
    val recommended: String?
)

data class SteamScreenshotDto(
    @JsonProperty("path_thumbnail") val thumbnail: String?,
    @JsonProperty("path_full") val full: String?
)

data class SteamMovieDto(
    @JsonProperty("name") val name: String?,
    @JsonProperty("highlight") val highlight: Boolean?,
    @JsonProperty("mp4") val mp4: SteamMovieSourceDto?,
    @JsonProperty("webm") val webm: SteamMovieSourceDto?,
    @JsonProperty("hls_h264") val hlsUrl: String?,  // .m3u8 file
    @JsonProperty("dash_h264") val dashUrl: String? // .mpd file
)

data class SteamMovieSourceDto(
    @JsonProperty("480") val sd: String?,
    @JsonProperty("max") val hd: String?
)

data class SteamReleaseDateDto(
    @JsonProperty("date") val date: String?
)

data class SteamPlatformsDto(
    @JsonProperty("windows") val windows: Boolean,
    @JsonProperty("mac") val mac: Boolean,
    @JsonProperty("linux") val linux: Boolean
)

data class SteamGenreDto(
    @JsonProperty("description") val description: String?
)