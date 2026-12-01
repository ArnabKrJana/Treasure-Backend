# Layer 2: Service Unit Tests (`com.treasure.treasurebackend.service`)

## What Are Layer 2 Service Tests?

Your **Service layer** (`service/impl/`) holds the brain of the app — caching rules, token rotation, admin safety locks, wishlist self-healing, and multi-API aggregation. Unlike Layer 1 utilities, services talk to PostgreSQL repositories, Redis, RabbitMQ, and external HTTP clients (ITAD, IGDB, Steam).

In Layer 2, we still do **not** boot Spring Boot or Docker. Instead, we replace those external dependencies with **MockK** fakes so we can:
- Control what the database/Redis/API returns (`every { ... } returns ...`)
- Verify that expensive or dangerous calls were/weren't made (`verify(exactly = 0) { ... }`)
- Capture objects passed into `.save()` (`slot<T>()`) to inspect exact fields
- Run Kotlin `suspend` functions directly using `runTest { ... }` from `kotlinx-coroutines-test`

---

## How to Run Layer 1 + Layer 2 with JaCoCo Coverage

```powershell
.\gradlew.bat test --tests "com.treasure.treasurebackend.unit.*" --tests "com.treasure.treasurebackend.service.*" jacocoTestReport
```

Open the visual coverage report in your browser:
`build/reports/jacoco/test/html/index.html`

---

## Measured Coverage Baseline (After Layer 1 + Layer 2)

- **Total tests passing:** **58** (21 Layer 1 + 37 Layer 2), 0 failures
- **Overall Line Coverage:** **59.3%** (`838 / 1413` lines)
- **Overall Instruction Coverage:** **58.2%** (`4865 / 8360` instructions)
- **Package Highlights:**
  - `util`: **100%** lines (`94/94`), **93.5%** branches
  - `service.impl`: **74.1%** lines (`407/549`)
  - `controller`, `interceptor`, `exception`: **0%** (coming in **Layer 3 `@WebMvcTest`**!)

---

## Summary of What We Tested (6 Files, 37 Tests)

| Test File | Service Tested | Tests | Key Rules Proven |
| :--- | :--- | :---: | :--- |
| [`TwitchTokenServiceImplTest.kt`](TwitchTokenServiceImplTest.kt) | [`TwitchTokenServiceImpl.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/service/impl/TwitchTokenServiceImpl.kt) | 2 | Redis token hit skips Twitch OAuth call; cache miss stores token with 1-hour safety buffer (`expiresIn - 3600s`). |
| [`AdminServiceImplTest.kt`](AdminServiceImplTest.kt) | [`AdminServiceImpl.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/service/impl/AdminServiceImpl.kt) | 8 | Super-admin cannot be banned (`SecurityException`), banning/unbanning/promoting evicts Redis cache `"user:{id}"`, stats aggregation. |
| [`WishlistServiceImplTest.kt`](WishlistServiceImplTest.kt) | [`WishlistItemServiceImpl.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/service/impl/WishlistItemServiceImpl.kt) | 6 | Wishlist toggle add/remove, Redis price map skips misses, automatic DB self-healing (`"Restoring Data..."`) for missing wishlist games. |
| [`AuthServiceImplTest.kt`](AuthServiceImplTest.kt) | [`AuthServiceImpl.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/service/impl/AuthServiceImpl.kt) | 6 | Refresh token rotation deletes old token & blacklists old JWT in Redis; expired token cleanup; banned user wipes all sessions. |
| [`DriveSyncServiceImplTest.kt`](DriveSyncServiceImplTest.kt) | [`DriveSyncServiceImpl.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/service/impl/DriveSyncServiceImpl.kt) | 4 | Rejects queueing when Drive isn't linked; persists `DriveSyncLog` rows and publishes each log ID to RabbitMQ; status mapping & failure marking. |
| [`GameServiceImplTest.kt`](GameServiceImplTest.kt) | [`GameServiceImpl.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/service/impl/GameServiceImpl.kt) | 11 | DB cache hit skips ITAD; `4x` over-fetch for Mac deals; Redis count caching; `mergeAndSaveGames` preserves enriched Steam data; concurrent Steam + ITAD enrichment. |

---

## Key MockK & Interview Patterns Used Here

### 1. Behavior Verification (`verify(exactly = 0)`) — Proving Caching Works
Testing the return value isn't enough for caching! In [`TwitchTokenServiceImplTest.kt`](TwitchTokenServiceImplTest.kt) and [`GameServiceImplTest.kt`](GameServiceImplTest.kt), we assert:
```kotlin
verify(exactly = 0) { itadClient.getDeals(any(), any(), any(), any(), any()) }
```
This **proves** your cache hit actually saved an external HTTP call.

### 2. Argument Capturing (`slot<T>()`) — Inspecting What Gets Saved
When `wishlistRepository.save(...)` or `refreshTokenRepository.save(...)` is called inside a service, the caller never sees the entity saved to Postgres. Using `slot<RefreshToken>()` in [`AuthServiceImplTest.kt`](AuthServiceImplTest.kt) lets us inspect the captured object and prove that:
- The **hashed** refresh token (not the raw string) was saved to Postgres.
- The **new** refresh token differs from the old rotated token.

### 3. Stubbing Kotlin Extension Functions (`findByIdOrNull`)
In [`AdminServiceImpl.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/service/impl/AdminServiceImpl.kt), the code calls Spring Data's Kotlin extension `userRepository.findByIdOrNull(id)`. Under the hood, that extension calls Java's `userRepository.findById(id).orElse(null)`. In MockK, we stub the real interface method:
```kotlin
every { userRepository.findById(1L) } returns Optional.of(superAdmin)
```

### 4. Why `service.impl` Coverage Is 74.1% (Real Testability Discovery!)
Notice the remaining ~26% uncovered lines in `service.impl` are mainly:
- `AuthServiceImpl.loginWithGoogle` & `linkGoogleDrive` — they create `GoogleIdTokenVerifier` and `GoogleAuthorizationCodeTokenRequest` inline inside the method instead of injecting a Spring bean/helper.
- `DriveSyncServiceImpl.processSingleSyncTask` — creates `GoogleRefreshTokenRequest` inline and uses `RestClient` directly.
- Retries on `GameServiceImpl` — Layer 4 (`WireMockRetryAndApiIntegrationTest`) uncovered that `@Retryable` didn't replay Kotlin `suspend` functions, so it was replaced with `retryTransient` (`RetryUtils.kt`) and tested end-to-end against WireMock in **Layer 4**.

Spotting *why* certain methods resist pure unit testing—and knowing whether to refactor via Dependency Injection or cover them in integration tests—is a classic senior-level interview answer.
