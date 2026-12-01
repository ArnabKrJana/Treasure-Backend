# Layer 3: Web, Security & Rate-Limit Slice Tests (`com.treasure.treasurebackend.web`)

## What Does `@WebMvcTest` Do? (Plain-English Explanation)

Think of your backend as a restaurant:
- **Layer 1 & 2** tested the kitchen recipes (utilities & services) directly in Kotlin without opening the front door.
- **Layer 3 (`@WebMvcTest`)** opens **only the front door (the HTTP / Web layer)** without starting PostgreSQL, Redis, RabbitMQ, or real services.

When you put `@WebMvcTest(AuthController::class)` on a test class, Spring Boot spins up a lightweight mini-server inside `MockMvc` containing **only**:
- Your `@RestController` routes, `@PathVariable` / `@RequestParam` / `@RequestBody` binding
- Bean Validation (`@Valid`, `@NotBlank`, `@NotEmpty`)
- Jackson 3 JSON serialization/deserialization (including `Page` via `VIA_DTO`)
- `@RestControllerAdvice` ([`GlobalExceptionHandler.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/exception/GlobalExceptionHandler.kt))
- `WebMvcConfigurer` interceptors ([`WebMvcConfig.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/config/WebMvcConfig.kt))
- Spring Security filter chain when imported ([`SecurityConfig.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/security/SecurityConfig.kt) + [`JwtAuthenticationFilter.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/security/JwtAuthenticationFilter.kt))

Because services, repositories, and Redis are **not** loaded, we provide fake versions using `@MockitoBean` inside [`BaseWebMvcTest.kt`](BaseWebMvcTest.kt) so all controller tests share one clean setup without duplicating boilerplate.

---

## How to Run Layer 1 + 2 + 3 with JaCoCo Coverage

```powershell
.\gradlew.bat test --tests "com.treasure.treasurebackend.unit.*" --tests "com.treasure.treasurebackend.service.*" --tests "com.treasure.treasurebackend.web.*" jacocoTestReport
```

---

## Measured Coverage Progress (After Layer 3)

- **Total tests passing:** **77** (21 Layer 1 + 37 Layer 2 + 19 Layer 3), 0 failures
- **Overall Line Coverage:** `59.3%` → **71.5%** (`1013 / 1416` lines)
- **Overall Instruction Coverage:** `58.2%` → **68.0%** (`5693 / 8372` instructions)
- **Package Jumps from Layer 3:**
  - `security`: `28.0%` → **100.0%** lines (`93 / 93`)
  - `exception`: `0%` → **100.0%** lines (`19 / 19`)
  - `interceptor`: `0%` → **96.2%** lines (`25 / 26`)
  - `controller`: `0%` → **47.7%** lines (`42 / 88`)

---

## Real Production Bug Caught by Layer 3!

While running `SecurityAndJwtFilterWebTest`, calling `GET /admin/stats` with a valid **`Role.USER`** JWT returned **HTTP `500 Internal Server Error` instead of `403 Forbidden`**!

**Why?**
1. `@PreAuthorize("hasAuthority('admin:view_stats')")` on `AdminController` throws Spring Security's `AuthorizationDeniedException` (a subclass of `AccessDeniedException`).
2. [`GlobalExceptionHandler.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/exception/GlobalExceptionHandler.kt) had a catch-all `@ExceptionHandler(Exception::class)` that caught it *before* Spring Security could translate it to 403, turning an authorization denial into a 500 error.
3. **The Fix:** Added `@ExceptionHandler(AccessDeniedException::class)` returning **403 Forbidden** (`{"error": "Access denied"}`).

*(Also learned two Spring Boot 4 + Kotlin gotchas: in Spring Boot 4, `@WebMvcTest` needs `@Import(SecurityConfig::class, JwtAuthenticationFilter::class, JwtService::class)` to load custom security rules instead of default CSRF; and Kotlin `suspend fun` controller methods execute via Servlet Async Dispatch, so `MockMvc` uses `request().asyncStarted()` + `asyncDispatch(...)` — which directly exercises `DispatcherType.ASYNC` in `SecurityConfig`.)*

### Why `@MockitoBean` Here Instead of MockK?
- MockK **is** compatible with Spring Boot (via `com.ninja-squad:springmockk`'s `@MockkBean`), **not** incompatible.
- Spring Boot 4's `spring-boot-starter-webmvc-test` ships `@MockitoBean` built-in via Spring Framework's `BeanOverride` API, so we used `@MockitoBean` inside `@WebMvcTest` to avoid extra third-party bridge dependencies, while still using **MockK** in non-Spring tests like [`RateLimitInterceptorTest.kt`](RateLimitInterceptorTest.kt) and Layer 2 services where Kotlin `suspend` functions (`coEvery`) shine.

---

## Summary of What We Tested (5 Files, 19 Tests)

| Test File | What It Covers | Tests | Key Rules Proven |
| :--- | :--- | :---: | :--- |
| [`AuthControllerWebTest.kt`](AuthControllerWebTest.kt) | [`AuthController.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/controller/AuthController.kt) + Validation + Error JSON | 5 | Public `/auth/**` routes bypass auth/CSRF; `@Valid` blank `idToken` returns 400 with field details; unsupported provider returns 401; Bearer token extracted on `/refresh` and `/logout`. |
| [`SecurityAndJwtFilterWebTest.kt`](SecurityAndJwtFilterWebTest.kt) | [`SecurityConfig.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/security/SecurityConfig.kt) + [`JwtAuthenticationFilter.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/security/JwtAuthenticationFilter.kt) | 6 | Missing JWT → 401; blacklisted Redis JWT → 401; banned user JWT → 403; active `USER` accesses `suspend` wishlist via `asyncDispatch`; `USER` on `/admin/stats` → 403; `ADMIN` on `/admin/stats` → 200. |
| [`GameControllerWebTest.kt`](GameControllerWebTest.kt) | [`GameController.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/controller/GameController.kt) + Page JSON + 500 Sanitization | 3 | `/games/deals` requires auth (401); `suspend` page endpoint serializes via `VIA_DTO` (`$.page.totalElements`); unhandled exceptions return sanitized 500 without leaking traces. |
| [`UserControllerWebTest.kt`](UserControllerWebTest.kt) | [`UserController.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/controller/UserController.kt) | 3 | Empty `items: []` on Drive sync returns 400 validation JSON; valid Drive sync returns **202 Accepted**; `DELETE /users/me` extracts Bearer token and deletes account. |
| [`RateLimitInterceptorTest.kt`](RateLimitInterceptorTest.kt) | [`RateLimitInterceptor.kt`](../../../../../../main/kotlin/com/treasure/treasurebackend/interceptor/RateLimitInterceptor.kt) | 2 | Allowed requests set `X-RateLimit-Remaining` and key anonymous users by `rate_limit:ip:{ip}`; exhausted buckets return **429 Too Many Requests** + `X-RateLimit-Retry-After` and key logged-in users by `rate_limit:user:{id}`. |
