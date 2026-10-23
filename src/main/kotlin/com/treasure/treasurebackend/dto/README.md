# Package `com.treasure.treasurebackend.dto` & `dto.itadResponseDto`

## Overview

The `dto` package and its sub-package `dto.itadResponseDto` define Data Transfer Objects (DTOs), request payloads, response representations, and custom Jackson deserializers for the **Treasure Backend** application.

These models serve three primary architectural roles:
1. **API Contracts**: Defining strongly typed request and response schemas for REST endpoints (e.g. authentication, administrative operations, user drive linking, and sync statuses).
2. **External Ingestion Models**: Deserializing raw JSON responses from external services (IGDB, Twitch OAuth2, Steam Storefront, and IsThereAnyDeal).
3. **Resilient Deserialization**: Accommodating third-party API quirks (such as Steam returning empty arrays `[]` instead of JSON objects for missing hardware specifications).

---

## Files in this Package

| File | Primary Classes | Purpose |
| :--- | :--- | :--- |
| [`AdminDtos.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/dto/AdminDtos.kt) | `UserStatusUpdateRequest` | Request payload for modifying user account status (e.g., banning or reinstating accounts). |
| [`AuthDtos.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/dto/AuthDtos.kt) | `GoogleLoginRequest`, `RefreshTokenRequest`, `DriveAccessRequest`, `AuthResponse`, `MessageResponse`, `DriveAccessResponse`, `UserDto` | Authentication and account management requests/responses, token pair models, and user profile views. |
| [`DriveSyncDtos.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/dto/DriveSyncDtos.kt) | `DriveSyncRequest`, `DriveSyncItemDto`, `DriveSyncStatusResponse` | Cloud media synchronization batch requests and asynchronous task status responses. |
| [`IgdbGameDto.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/dto/IgdbGameDto.kt) | `IgdbGameDto`, `IgdbImage`, `IgdbCategory`, `IgdbExternalGame`, `IgdbCountDto` | Ingestion models for IGDB game catalog metadata, cover artwork, platforms, and count projections. |
| [`PlatformStatsDto.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/dto/PlatformStatsDto.kt) | `PlatformStatsDto` | Telemetry response aggregating platform users, bans, administrators, wishlists, and cataloged games. |
| [`SteamAppResponse.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/dto/SteamAppResponse.kt) | `SteamAppResponse`, `SteamGameDataDto`, `SteamRequirementsDto`, `SteamScreenshotDto`, `SteamMovieDto`, `SteamReleaseDateDto`, etc. | Data models for Steam storefront app details, media URLs (screenshots, trailers), and hardware specs. |
| [`SteamRequirementsDeserializer.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/dto/SteamRequirementsDeserializer.kt) | `SteamRequirementsDeserializer` | Custom Jackson deserializer handling Steam's polymorphic return of empty arrays `[]` for missing hardware requirements. |
| [`TwitchTokenResponse.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/dto/TwitchTokenResponse.kt) | `TwitchTokenResponse` | Response model for Twitch OAuth2 client credentials tokens. |
| [`ItadGameInfoDto.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/dto/itadResponseDto/ItadGameInfoDto.kt) | `ItadGameInfoDto`, `ItadCompanyDto` | External response model mapping ITAD game metadata and Steam App ID associations. |
| [`ItadOverviewResponseDto.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/dto/itadResponseDto/ItadOverviewResponseDto.kt) | `ItadOverviewResponseDto`, `ItadOverviewPriceDto`, `ItadOverviewDealDto` | Price overview responses containing current and historical price cuts across storefronts. |
| [`ItadResponseDto.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/dto/itadResponseDto/ItadResponseDto.kt) | `ItadResponseDto`, `ItadDealItemDto`, `ItadAssetsDto`, `ItadDealDetailDto`, `ItadShopDto`, `ItadPriceDto`, `ItadPlatformDto` | Ingestion models for IsThereAnyDeal paginated store deals and banner assets. |
| [`ItadSearchItemDto.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/dto/itadResponseDto/ItadSearchItemDto.kt) | `ItadSearchItemDto`, `ItadSearchAssetsDto` | Ingestion model for IsThereAnyDeal keyword search results. |

---

## Detailed Model & Ingestion Logic

### 1. Custom Deserialization (`SteamRequirementsDeserializer`)
Steam's Web API exhibits a notable quirk: when hardware requirements (PC, Mac, or Linux) are unavailable, the API returns an empty JSON array (`[]`) instead of an object or `null`. Standard object deserializers crash on encountering array tokens when expecting object definitions. 
`SteamRequirementsDeserializer` extends Jackson 3's `ValueDeserializer<SteamRequirementsDto>`:
- If `node.isArray`, it gracefully intercepts the empty array and returns `null`.
- If an object is present, it extracts `"minimum"` and `"recommended"` text fields into a `SteamRequirementsDto`.

### 2. Validation & Security (`jakarta.validation.constraints`)
Request DTOs like `GoogleLoginRequest`, `RefreshTokenRequest`, `DriveAccessRequest`, and `DriveSyncRequest` use `@field:NotBlank` and `@field:NotEmpty` annotations to ensure invalid or empty requests are rejected at the controller boundary before reaching the service layer.
