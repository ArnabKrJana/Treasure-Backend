package com.treasure.treasurebackend.controller

import com.treasure.treasurebackend.dto.AuthResponse
import com.treasure.treasurebackend.dto.GoogleLoginRequest
import com.treasure.treasurebackend.dto.MessageResponse
import com.treasure.treasurebackend.dto.RefreshTokenRequest
import com.treasure.treasurebackend.service.AuthService
import com.treasure.treasurebackend.util.extractAccessToken
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * REST controller managing authentication operations, federated identity login,
 * token lifecycle maintenance, and session revocation.
 *
 * Endpoints under `/auth` are accessible without pre-existing authentication credentials,
 * allowing clients to initiate authentication sessions or refresh expiring access tokens.
 *
 * @property authService The authentication service responsible for token issuance,
 *                        third-party identity verification, session rotation, and logout cleanup.
 */
@RestController
@RequestMapping("/auth")
class AuthController(
    private val authService: AuthService
) {

    /**
     * Authenticates a user through a federated OAuth2/OpenID Connect identity provider.
     *
     * Currently verifies and processes Google OAuth2 ID tokens. Validates that the requested
     * [provider] is supported, verifies the cryptographic signature of the ID token against Google's
     * public keys, provisions or updates the internal user record, and issues a fresh JWT pair.
     *
     * Endpoint Specification: `POST /api/v1/auth/{provider}`
     *
     * @param provider The identity provider name (e.g., `"google"`).
     * @param request [GoogleLoginRequest] containing the Google ID token obtained from Google OAuth client.
     * @return [ResponseEntity] containing [AuthResponse] with the newly minted access token,
     *         refresh token, user details, and HTTP status 200 (OK).
     * @throws IllegalArgumentException If an unsupported provider name is specified.
     */
    @PostMapping("/{provider}")
    fun login(
        @PathVariable provider: String,
        @Valid @RequestBody request: GoogleLoginRequest
    ): ResponseEntity<AuthResponse> {
        if (provider.lowercase() != "google") {
            throw IllegalArgumentException("Unsupported provider: $provider")
        }

        val response = authService.loginWithGoogle(request.idToken)
        return ResponseEntity.ok(response)
    }

    /**
     * Refreshes an expired or expiring access token using a valid refresh token.
     *
     * Extracts the existing Bearer access token from the incoming HTTP request's `Authorization`
     * header, validates the supplied [RefreshTokenRequest.refreshToken], performs token rotation,
     * and returns a new access and refresh token pair.
     *
     * Endpoint Specification: `POST /api/v1/auth/refresh`
     *
     * @param request [RefreshTokenRequest] containing the client's current refresh token.
     * @param httpRequest The raw [HttpServletRequest] used to extract the Bearer access token.
     * @return [ResponseEntity] containing [AuthResponse] with renewed access and refresh tokens, alongside HTTP status 200 (OK).
     */
    @PostMapping("/refresh")
    fun refreshSession(
        @Valid @RequestBody request: RefreshTokenRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<AuthResponse> {
        val oldAccessToken = httpRequest.extractAccessToken()
        val response = authService.refreshSession(request.refreshToken, oldAccessToken)
        return ResponseEntity.ok(response)
    }

    /**
     * Terminates the current user session and invalidates active tokens.
     *
     * Extracts the active Bearer access token from the `Authorization` header, revokes the
     * provided refresh token from the database, and blacklists the access token until its
     * natural expiration to prevent reuse.
     *
     * Endpoint Specification: `POST /api/v1/auth/logout`
     *
     * @param request [RefreshTokenRequest] containing the refresh token to be revoked.
     * @param httpRequest The raw [HttpServletRequest] used to extract the Bearer access token for blacklisting.
     * @return [ResponseEntity] containing [MessageResponse] with a confirmation message and HTTP status 200 (OK).
     */
    @PostMapping("/logout")
    fun logout(
        @Valid @RequestBody request: RefreshTokenRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<MessageResponse> {
        val accessToken = httpRequest.extractAccessToken()
        authService.logout(request.refreshToken, accessToken)

        return ResponseEntity.ok(MessageResponse("Successfully logged out"))
    }
}
