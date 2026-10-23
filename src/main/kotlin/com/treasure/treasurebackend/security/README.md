# Package `com.treasure.treasurebackend.security`

## Overview

The `security` package provides the complete authentication, authorization, and cryptographic token foundation for the **Treasure Backend** application.

It establishes a stateless, token-based security architecture built upon:
- **Spring Security 6** with declarative method-level authorization (`@EnableMethodSecurity`, `@PreAuthorize`).
- **JSON Web Tokens (JWT)** for short-lived, digitally signed access tokens using HMAC-SHA256.
- **Opaque Cryptographic Refresh Tokens** stored securely as SHA-256 hashes in PostgreSQL.
- **High-Performance Redis Caching** for instant token blacklisting and user principal caching (15-minute TTL).
- **Asynchronous Coroutine Dispatching** enabling seamless security context propagation across Spring Web non-blocking request threads (`DispatcherType.ASYNC`).

---

## Files in this Package

| File | Type | Primary Responsibilities |
| :--- | :--- | :--- |
| [`JwtAuthenticationFilter.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/security/JwtAuthenticationFilter.kt) | Servlet Filter (`OncePerRequestFilter`) | Extracts Bearer tokens from incoming HTTP headers, checks Redis revocation blacklists, verifies token validity, populates cached user principals, checks account ban status, and establishes Spring Security context authentication. |
| [`JwtService.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/security/JwtService.kt) | Domain Service (`@Service`) | Issues HMAC-SHA256 signed access tokens, generates opaque dual-UUID refresh tokens, parses and verifies token claims, extracts user identifiers, checks token expiration, and computes SHA-256 token hashes for persistent storage. |
| [`SecurityConfig.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/security/SecurityConfig.kt) | Configuration (`@Configuration`) | Configures the `SecurityFilterChain`, disables CSRF and session cookies in favor of stateless authentication, defines public vs. protected URL route patterns, configures Swagger/OpenAPI accessibility, and registers the JWT filter before standard password authentication. |

---

## Detailed Business Logic & Security Architecture

### 1. Request Interception Pipeline (`JwtAuthenticationFilter`)
1. **Header Parsing**:
   - Inspects the incoming `Authorization` HTTP header.
   - If missing or does not start with the `Bearer ` prefix, the filter yields execution downstream, allowing public endpoints to proceed or protected endpoints to be rejected by the security filter chain.
2. **Revocation Blacklist Check**:
   - Strips the `Bearer ` prefix to isolate the raw JWT string.
   - Queries Redis for the key `blacklist:<token>`.
   - If the key exists (indicating the user logged out, deleted their account, or rotated tokens), the request is immediately aborted with HTTP 401 Unauthorized (`"Token has been revoked."`).
3. **Cryptographic Validation & User Hydration**:
   - Calls `JwtService.isValidToken(accessToken)`.
   - Extracts the numeric user database ID from the `subject` claim.
   - Checks Redis cache (`user:<userId>`) for a pre-hydrated `User` entity.
   - On cache miss, queries PostgreSQL via `UserRepository.findByIdOrNull(userId)` and populates Redis with a 15-minute cache lifespan.
4. **Account Moderation Guard**:
   - Evaluates `user.status`. If `UserStatus.BANNED`, halts the request immediately with HTTP 403 Forbidden (`"This account is banned."`).
5. **Security Context Establishment**:
   - Maps the user's role authorities (`Role.authorities`) to `SimpleGrantedAuthority` collections.
   - Instantiates a `UsernamePasswordAuthenticationToken` containing the user principal and authorities.
   - Injects the authentication token into `SecurityContextHolder.getContext()`.

### 2. Cryptographic Token Lifecycle (`JwtService`)
- **Access Tokens**:
  - Signed using symmetric HMAC-SHA256 with a secret key derived from `jwt.secret-key`.
  - Encodes the user's database ID as the primary subject, along with `email` and `role` claims.
  - Expiration is defined by `jwt.access-token-expiration` (e.g. 15 minutes).
- **Refresh Tokens**:
  - Generated as dual random UUID strings (`UUID-UUID`), providing 256 bits of entropy.
  - Refresh tokens are treated as opaque credentials; only their SHA-256 cryptographic digest is stored in the PostgreSQL database.
- **Token Hashing**:
  - Employs `MessageDigest.getInstance("SHA-256")` and Base64 encoding.
  - Prevents exposed database dumps from compromising active user refresh tokens.

### 3. Spring Security Architecture (`SecurityConfig`)
- **Stateless Session Management**:
  - Enforces `SessionCreationPolicy.STATELESS` to prevent session fixation and resource exhaustion on backend nodes.
  - Disables default CSRF protection, form login, and HTTP Basic authentication.
- **Route Authorization Rules**:
  - `/auth/**`: Publicly accessible for login, token refresh, and logout.
  - `/actuator/health`: Publicly accessible for health probes and container orchestrators.
  - `/actuator/**`: Restricted to users with the `admin:view_stats` authority.
  - `/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html`: Publicly accessible for interactive API exploration.
  - `DispatcherType.ASYNC`: Permitted to allow asynchronous Spring Web coroutine request execution.
  - Any other request: Requires valid authentication. Dynamic admin permissions are further enforced using `@PreAuthorize` annotations on individual controller methods.
