# Layer 1: Pure Unit Tests (`com.treasure.treasurebackend.unit`)

## What Are Pure Unit Tests?

A **pure unit test** checks one small piece of code in complete isolation:
- **No Spring Boot startup** (no `@SpringBootTest`)
- **No database, Redis, RabbitMQ, or internet calls**
- **No mocking frameworks** (no MockK/Mockito needed)

You simply create the class or call the function directly with sample inputs and check that it returns the exact output (or throws the expected error). Every test follows the **Arrange → Act → Assert** pattern and runs in milliseconds.

---

## How to Run Only Layer 1 Tests

```powershell
.\gradlew.bat test --tests "com.treasure.treasurebackend.unit.*"
```

> **Why the `--tests` filter?**  
> Running plain `.\gradlew.bat test` also runs the default `TreasureBackendApplicationTests` (`@SpringBootTest`), which tries to boot the entire Spring application and connect to PostgreSQL, Redis, RabbitMQ, and external API env vars. Filtering to `unit.*` lets you verify core logic anytime in ~3.5 seconds with zero infrastructure running.

---

## Summary of What We Tested (5 Files, 21 Tests)

| Test File | Source Code Tested | Tests | Why It Matters |
| :--- | :--- | :---: | :--- |
| [`JwtServiceTest.kt`](JwtServiceTest.kt) | [`JwtService.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/security/JwtService.kt) | 8 | Proves login tokens can't be forged, tampered with, or accepted after expiry, and refresh tokens are hashed safely. |
| [`MappersTest.kt`](MappersTest.kt) | [`Mappers.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/util/Mappers.kt) | 5 | Proves messy external API data (ITAD & IGDB) converts cleanly into our `GameEntity` without missing images, prices, or Steam IDs. |
| [`SteamRequirementsDeserializerTest.kt`](SteamRequirementsDeserializerTest.kt) | [`SteamRequirementsDeserializer.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/dto/SteamRequirementsDeserializer.kt) & [`SteamAppResponse.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/dto/SteamAppResponse.kt) | 2 | Prevents crashes when Steam's API sends `[]` (empty array) instead of `{}` (object) for PC/Mac/Linux requirements. |
| [`EntityEqualityTest.kt`](EntityEqualityTest.kt) | [`Users.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/entity/Users.kt) & [`GameEntity.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/entity/GameEntity.kt) | 3 | Protects Hibernate/JPA collections (`Set`, dirty checking) from losing unsaved users or breaking lookups after DB IDs are assigned. |
| [`HttpUtilsTest.kt`](HttpUtilsTest.kt) | [`HttpUtils.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/util/HttpUtils.kt) | 3 | Proves `Authorization: Bearer <token>` headers are parsed cleanly and bad/missing headers never cause crashes. |

---

## Plain-English Breakdown (What Each File Tests & Why)

### 1. [`JwtServiceTest.kt`](JwtServiceTest.kt) — Authentication & Token Security (8 tests)
Your app relies on JWT access tokens and hashed refresh tokens so users stay logged in securely without server sessions.

- **Valid token round-trip:** Creates an access token for a user (`id = 99`) and checks that it has 3 JWT segments (`header.payload.signature`), passes `isValidToken()`, is not expired, and returns `99` from `extractUserId()`.
- **Expired token rejection:** Creates a token with a `-1000 ms` lifetime (already expired 1 second ago) and proves `isValidToken()` returns `false`.
- **Library quirk check (`isTokenExpired`):** Proves that calling `isTokenExpired()` directly on an expired token throws JJWT's `ExpiredJwtException` (because JJWT validates expiry during parsing before returning claims). `isValidToken()` catches that exception safely and returns `false`.
- **Wrong secret key rejection:** Signs a token with Secret A and verifies it with Secret B → returns `false` (proves attackers can't sign fake tokens with their own key).
- **Tampered payload rejection:** Takes a real token, swaps its middle payload (e.g., changing role to `ADMIN`) while keeping the original signature → `isValidToken()` returns `false`.
- **Malformed / blank tokens:** Passes `""` and `"not-a-jwt-token"` → returns `false` instead of crashing the filter.
- **Refresh token uniqueness:** Calls `generateRefreshToken()` twice and checks both are non-blank dual-UUID strings (73 chars) and not equal to each other.
- **Refresh token hashing:** Proves `hashToken()` always produces the exact same Base64 SHA-256 hash for the same input, differs from the raw token (so DB leaks don't expose raw tokens), and differs for different inputs.

---

### 2. [`MappersTest.kt`](MappersTest.kt) — External API → Database Entity Mapping (5 tests)
Treasure-Backend merges game data from multiple third-party APIs (IsThereAnyDeal and IGDB). If a mapper picks the wrong field or crashes on `null`, your catalog breaks or shows broken images.

- **ITAD deal mapping (happy path):** Verifies `ItadDealItemDto.toEntity(DealCategory.HOT_DEALS)` copies the title, store name, original/current price, discount %, supported platforms, category tag, and **prefers `bannerUrl` over `boxArt`** when both exist.
- **ITAD deal null/fallback safety:** Verifies it falls back to `boxArt` when `bannerUrl` is `null`, and doesn't crash when `assets` or `platforms` are completely `null`.
- **ITAD search mapping:** Verifies `ItadSearchItemDto.toEntity()` assigns default `0.0` prices, `"Multiple"` as store name, `DealCategory.SEARCH`, and falls back to `boxArt` when needed.
- **IGDB Steam ID extraction:** IGDB lists external store links with category codes (`1` = Steam). This test proves `IgdbGameDto.toEntity()` picks the Steam UID as `GameEntity.id`, sets `primaryStore = "Steam"`, builds `t_cover_big` / `t_1080p` CDN image URLs, and skips `null` artwork/genre entries.
- **IGDB fallback when no Steam link exists:** Verifies that if `category == 1` is missing, it falls back to IGDB's own `id`, sets `primaryStore = null`, and handles all-null optional fields safely.

---

### 3. [`SteamRequirementsDeserializerTest.kt`](SteamRequirementsDeserializerTest.kt) — Surviving Weird Steam JSON (2 tests)
Real-world APIs are messy. The Steam Storefront API normally sends an object like `{"minimum": "...", "recommended": "..."}`, **but when requirements don't exist (common on Mac/Linux), Steam sends `[]` (an empty array)** instead of `null` or `{}`. Normally, Jackson crashes when it expects an object and sees `[`!

- **Empty array `[]` → `null`:** Uses Spring Boot 4's Jackson 3 `jacksonObjectMapper()` to parse realistic `SteamAppResponse` JSON where `pc_requirements`, `mac_requirements`, and `linux_requirements` are `[]`, proving our custom [`SteamRequirementsDeserializer.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/dto/SteamRequirementsDeserializer.kt) converts them cleanly to `null` instead of throwing an exception.
- **Normal object + partial object:** Parses a payload where `pc_requirements` has both `minimum` and `recommended`, `mac_requirements` is `[]` (`null`), and `linux_requirements` only has `minimum` (`recommended` is `null`). This also verifies Jackson 3 properly honors both `@JsonProperty` and `@JsonDeserialize` on [`SteamAppResponse.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/dto/SteamAppResponse.kt).

---

### 4. [`EntityEqualityTest.kt`](EntityEqualityTest.kt) — Hibernate/JPA Identity Rules (3 tests)
Think of a `HashSet` like numbered lockers: `hashCode()` decides **which locker** an object goes into, and `equals()` checks if two items in that locker are the same.

- **Two unsaved `User`s (`id == 0L`) are NOT equal:** Before saving to PostgreSQL, every new `User` starts with `id = 0L`. If `equals()` blindly checked `id == other.id`, two brand-new users (Alice and Bob) would look identical (`0 == 0`) and a `Set` would silently drop one! Our test proves two separate unsaved users are unequal, while a user always equals itself (`alice === alice`).
- **Saved `User`s keep the same locker (`hashCode`) and match by `id`:** If `hashCode()` depended on `id`, putting a new user into a `Set` (`id = 0` → Locker #0) and then saving to PostgreSQL (`id = 15` → Locker #15) would make the `Set` lose track of the user! Because [`Users.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/entity/Users.kt) uses a constant `javaClass.hashCode()`, `hashCode()` never changes when Postgres assigns an ID, and two `User` objects with the same non-zero `id` are equal.
- **`GameEntity` equality uses `id` only:** Proves two `GameEntity` instances with the same `id` (even if price/discount changed) are considered equal and share the same `hashCode()`, while different `id`s are not equal.

---

### 5. [`HttpUtilsTest.kt`](HttpUtilsTest.kt) — Reading JWT Headers Safely (3 tests)
Uses Spring's lightweight `MockHttpServletRequest` POJO (no Spring container started) to verify [`HttpUtils.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/util/HttpUtils.kt):

- **`Bearer <token>` present:** Strips `"Bearer "` and returns just the raw JWT string.
- **Header missing:** Returns `""` instead of `null` or crashing.
- **Wrong scheme (e.g., `Basic ...`):** Returns `""` so non-Bearer headers aren't treated as JWTs.

---

## Architecture Takeaway (Great Interview Point)

You may notice that pure helper logic like `cleanSteamHtml()` and `parseRequirements()` in [`GameServiceImpl.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/service/impl/GameServiceImpl.kt) is **not** in Layer 1 yet. Why? Because those methods currently live inside `GameServiceImpl`, which requires 5 infrastructure dependencies (`ItadApiClient`, `IgdbApiClient`, `SteamApiClient`, `GameRepository`, `StringRedisTemplate`) in its constructor.

In interviews, this is called **"Pure Core vs. Impure Shell"**: keeping pure parsing/formatting functions in `util/` lets you test them in Layer 1 in milliseconds, while reserving **Layer 2 (MockK)** for orchestration logic that coordinates repositories, Redis, and HTTP clients.
