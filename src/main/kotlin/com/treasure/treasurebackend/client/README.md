# Package `com.treasure.treasurebackend.client` & `client.interceptor`

## Overview

The `client` package and its sub-package `client.interceptor` provide HTTP client integrations with external video game services, cloud backup providers, and identity platforms.

The application leverages **Spring declarative HTTP Interfaces** (`@HttpExchange`, `@GetExchange`, `@PostExchange`) powered by underlying `RestClient` infrastructure. This eliminates boilerplate HTTP code while supporting declarative request mapping, query parameter binding, and response deserialization.

Authentication credentials, API keys, and custom headers required by third-party APIs are transparently injected via specialized Spring `ClientHttpRequestInterceptor` components.

---

## Client Interfaces & Interceptors

| File | Interface / Class | External Service | Purpose |
| :--- | :--- | :--- | :--- |
| [`GoogleDriveApiClient.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/client/GoogleDriveApiClient.kt) | `GoogleDriveApiClient` | Google Drive v3 REST API | Uploads raw binary image media (`image/jpeg`) to user Google Drive storage. |
| [`IgdbApiClient.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/client/IgdbApiClient.kt) | `IgdbApiClient` | IGDB (Twitch Gaming API) | Executes Apicalypse query strings to fetch game catalogs and release count projections. |
| [`ItadApiClient.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/client/ItadApiClient.kt) | `ItadApiClient` | IsThereAnyDeal (ITAD) API v1/v2 | Retrieves store discounts, game lookup info, real-time price overviews, and keyword search results. |
| [`SteamApiClient.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/client/SteamApiClient.kt) | `SteamApiClient` | Steam Storefront Web API | Hydrates hardware specifications, developer/publisher info, screenshots, and video trailers by App ID. |
| [`TwitchAuthClient.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/client/TwitchAuthClient.kt) | `TwitchAuthClient` | Twitch OAuth2 Service | Exchanges client ID and secret for application client credentials Bearer tokens. |
| [`ClientHttpRequestInterceptor.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/client/interceptor/ClientHttpRequestInterceptor.kt) | `ItadAuthInterceptor` | IsThereAnyDeal (ITAD) | Injects the ITAD API key query parameter and normalizes comma encodings. |
| [`IgdbAuthInterceptor.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/client/interceptor/IgdbAuthInterceptor.kt) | `IgdbAuthInterceptor` | IGDB (Twitch) | Automatically injects the `Client-ID` header, dynamic Bearer token, and JSON Accept headers. |

---

## Detailed External Provider Integrations

### 1. Google Drive API (`GoogleDriveApiClient`)
- **Endpoint**: `/upload/drive/v3/files?uploadType=media`
- **Method**: `POST`
- **Payload**: Raw binary bytes (`ByteArray`) with `Content-Type: image/jpeg`.
- **Authorization**: Requires an OAuth2 Bearer token obtained dynamically via the user's stored Google Refresh Token.
- **Error Handling**: Non-2xx responses trigger retries or DLQ handling in `DriveSyncServiceImpl`.

### 2. IGDB API (`IgdbApiClient`)
- **Endpoints**:
  - `/games`: Ingests games matching custom Apicalypse filters (e.g. `platforms = (6) & hypes > 0`).
  - `/games/count`: Counts total matching games for pagination math.
- **Protocol**: Raw string request body formatted using IGDB's Apicalypse query syntax.
- **Authentication**: Managed transparently by `IgdbAuthInterceptor`.

### 3. IsThereAnyDeal API (`ItadApiClient`)
- **Endpoints**:
  - `/deals/v2`: Paginated deal queries with country code, sort filters (`-hot`, `-cut`), and shop filters.
  - `/games/info/v2`: Resolves store mappings (including Steam App ID) for a given ITAD game identifier.
  - `/games/overview/v2`: Obtains current prices, retail prices, and shop links for batch game IDs.
  - `/games/search/v1`: Keyword search across the ITAD catalog.
- **Authentication**: Managed transparently by `ItadAuthInterceptor`.

### 4. Steam Storefront API (`SteamApiClient`)
- **Endpoint**: `/appdetails?appids={appId}&cc={country}`
- **Method**: `GET`
- **Return Contract**: Keyed JSON mapping of Steam App ID string to `SteamAppResponse`.
- **Data Extracted**: PC minimum and recommended requirements HTML, trailers (HLS, DASH, MP4, WebM), developer/publisher arrays, release dates, and screenshot URLs.

### 5. Twitch Authentication (`TwitchAuthClient`)
- **Endpoint**: `https://id.twitch.tv/oauth2/token`
- **Method**: `POST`
- **Parameters**: `client_id`, `client_secret`, and `grant_type=client_credentials`.
- **Response**: `TwitchTokenResponse` containing the access token and expiration window in seconds.

---

## Interceptor Architectural Logic

### `ItadAuthInterceptor`
- **URI Modification**: Intercepts outgoing HTTP requests from `ItadApiClient`.
- **Comma Normalization**: Replaces URL-encoded commas (`%2C`) with raw commas (`,`), matching ITAD API shop filter specifications (`61,35,16`).
- **Key Injection**: Dynamically appends `key={apiKey}` as a query parameter (evaluating whether `?` or `&` is required).

### `IgdbAuthInterceptor`
- **Token Resolution**: Queries `TwitchTokenService.getValidAccessToken()`, resolving an unexpired token from Redis or invoking `TwitchAuthClient` on a cache miss.
- **Header Injection**:
  - `Client-ID`: Application client identifier.
  - `Authorization`: `Bearer {token}`.
  - `Accept`: `application/json`.
