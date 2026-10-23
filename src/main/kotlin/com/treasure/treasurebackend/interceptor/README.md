# Package `com.treasure.treasurebackend.interceptor`

## Overview

The `interceptor` package houses Spring Web MVC `HandlerInterceptor` implementations for cross-cutting HTTP request filtering, security enforcement, and traffic throttling in the **Treasure Backend** platform.

---

## Files in Package

| File | Component | Key Responsibilities |
| :--- | :--- | :--- |
| [`RateLimitInterceptor.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/interceptor/RateLimitInterceptor.kt) | `@Component RateLimitInterceptor` | Token-bucket rate limiting backed by Redis and Bucket4j, enforcing per-user and per-IP request quotas. |

---

## Detailed Business Logic & Rate Limiting Mechanics

### 1. Client Identity Resolution
- Evaluates the current Spring Security context (`SecurityContextHolder.getContext().authentication`):
  - **Authenticated Requests**: If the principal is an authenticated `User` entity, partitions the rate-limit bucket by unique user ID: `rate_limit:user:{userId}`.
  - **Anonymous / Public Requests**: Falls back to the client's network IP address, inspecting the `X-Forwarded-For` header or `request.remoteAddr`: `rate_limit:ip:{clientIp}`.

### 2. Distributed Token Bucket Configuration (Bucket4j + Redis)
- Utilizes `LettuceBasedProxyManager<ByteArray>` for atomic Compare-And-Swap (CAS) token bucket evaluation inside Redis.
- Configurable capacity and refill velocity via application properties:
  - `rate-limit.capacity`: Maximum bucket burst capacity (default: 5 tokens).
  - `rate-limit.refill`: Greedy refill amount (default: 2 tokens per second).

### 3. Response Headers & Throttling
- **Allowed Requests (`200 OK`)**:
  - Decrements 1 token from the bucket.
  - Injects `X-RateLimit-Remaining: {remainingTokens}` header in the HTTP response.
  - Returns `true` to allow request processing by downstream controllers.
- **Throttled Requests (`429 Too Many Requests`)**:
  - Injects `X-RateLimit-Retry-After: {seconds}` header indicating wait time until sufficient tokens are refilled.
  - Sets HTTP status to `429 Too Many Requests`.
  - Writes a JSON payload: `{"error": "Rate limit exceeded. Try again later."}`.
  - Returns `false` to immediately abort request execution.
