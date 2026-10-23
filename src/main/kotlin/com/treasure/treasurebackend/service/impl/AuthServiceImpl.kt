package com.treasure.treasurebackend.service.impl

import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeTokenRequest
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.treasure.treasurebackend.dto.AuthResponse
import com.treasure.treasurebackend.dto.DriveAccessResponse
import com.treasure.treasurebackend.dto.UserDto
import com.treasure.treasurebackend.entity.RefreshToken
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.Role
import com.treasure.treasurebackend.entity.enums.UserStatus
import com.treasure.treasurebackend.repository.RefreshTokenRepository
import com.treasure.treasurebackend.repository.UserRepository
import com.treasure.treasurebackend.security.JwtService
import com.treasure.treasurebackend.service.AuthService
import com.treasure.treasurebackend.util.Constants
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.util.Collections

/**
 * Concrete implementation of [AuthService] providing user authentication, Google ID token verification,
 * JWT generation, refresh token lifecycle management with rotation, and OAuth2 Google Drive integration.
 *
 * @property userRepository Persistence repository for user entity management.
 * @property jwtService Cryptographic service for issuing, parsing, and hashing JWT tokens.
 * @property refreshTokenRepository Persistence repository for hashed refresh token storage.
 * @property redisTemplate Template for managing token blacklists and user cache evictions in Redis.
 * @property googleClientId Client ID for Google OAuth2 client authentication.
 * @property refreshTokenExpirationMs Configured validity window (in milliseconds) for refresh tokens.
 * @property googleClientSecret Client secret for Google OAuth2 server-side token requests.
 * @property superAdminEmail Configured email address designating the root Super Administrator.
 */
@Service
class AuthServiceImpl(
    private val userRepository: UserRepository,
    private val jwtService: JwtService,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val redisTemplate: RedisTemplate<String, Any>,

    @Value("\${google.client-id}")
    private val googleClientId: String,

    @Value("\${jwt.refresh-token-expiration}")
    private val refreshTokenExpirationMs: Long,

    @Value("\${google.client-secret}")
    private val googleClientSecret: String,

    @Value("\${control.super-admin-email}")
    private val superAdminEmail: String
) : AuthService {

    private val verifier = GoogleIdTokenVerifier.Builder(NetHttpTransport(), GsonFactory.getDefaultInstance())
        .setAudience(Collections.singletonList(googleClientId))
        .build()

    /**
     * Authenticates a user with a Google ID token string.
     *
     * Cryptographically validates the token payload against Google's servers, extracts the user
     * subject identifier and email, provisions or updates the internal [User] entity, and issues
     * an [AuthResponse] containing an access and refresh token pair.
     *
     * @param idTokenString The Google OpenID Connect ID token from the client.
     * @return [AuthResponse] containing JWT tokens and user profile details.
     * @throws IllegalArgumentException If the ID token is malformed, invalid, or expired.
     * @throws IllegalStateException If the user account is banned.
     */
    @Transactional
    override fun loginWithGoogle(idTokenString: String): AuthResponse {
        val idToken: GoogleIdToken? = try {
            verifier.verify(idTokenString)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid Google ID Token")
        }

        if (idToken == null) {
            throw IllegalArgumentException("Invalid Google ID Token")
        }

        val payload = idToken.payload
        val providerId = payload.subject
        val email = payload.email

        var user = userRepository.findByProviderId(providerId)
        var isNewOrUpdated = false

        if (user == null) {
            user = User(
                email = email,
                providerId = providerId,
                fullName = payload["name"] as String?,
                profilePicture = payload["picture"] as String?
            )
            isNewOrUpdated = true
        }

        if (email == superAdminEmail && user.role != Role.ADMIN) {
            user.role = Role.ADMIN
            isNewOrUpdated = true
        }

        if (isNewOrUpdated) {
            user = userRepository.save(user)
        }

        if (user.status == UserStatus.BANNED) {
            throw IllegalStateException("This account has been banned.")
        }

        return generateAuthResponse(user)
    }

    /**
     * Rotates an active refresh token, revoking the previous token and generating a fresh JWT pair.
     *
     * Validates expiration and user ban status, blacklists the previous access token in Redis,
     * deletes the old refresh token from PostgreSQL, and persists a renewed refresh token.
     *
     * @param oldRefreshToken The raw client refresh token string.
     * @param oldAccessToken The current Bearer access token string to be blacklisted.
     * @return [AuthResponse] containing the new access token and refresh token.
     * @throws IllegalArgumentException If the refresh token is missing, corrupted, or expired.
     * @throws IllegalStateException If the account has been banned.
     */
    @Transactional
    override fun refreshSession(oldRefreshToken: String, oldAccessToken: String?): AuthResponse {
        val hashedToken = jwtService.hashToken(oldRefreshToken)

        val storedToken = refreshTokenRepository.findByToken(hashedToken)
            ?: throw IllegalArgumentException("Invalid Refresh Token")

        if (storedToken.expiryDate.isBefore(Instant.now())) {
            refreshTokenRepository.delete(storedToken)
            throw IllegalArgumentException("Refresh Token Expired. Please log in again.")
        }

        val user = storedToken.user

        if (user.status == UserStatus.BANNED) {
            refreshTokenRepository.deleteByUser(user)
            throw IllegalStateException("Account is banned.")
        }

        refreshTokenRepository.delete(storedToken)

        if (!oldAccessToken.isNullOrBlank()) {
            blacklistAccessToken(oldAccessToken)
        }
        return generateAuthResponse(user)
    }

    /**
     * Logs out the user by deleting their refresh token from PostgreSQL and blacklisting the access token.
     *
     * @param refreshToken The client's raw refresh token to revoke.
     * @param accessToken The Bearer access token to add to the Redis blacklist.
     */
    @Transactional
    override fun logout(refreshToken: String, accessToken: String) {
        val hashedToken = jwtService.hashToken(refreshToken)
        refreshTokenRepository.deleteByToken(hashedToken)

        blacklistAccessToken(accessToken)
    }

    /**
     * Deletes the specified user account, cascades deletion of all linked entities,
     * and blacklists the caller's active access token.
     *
     * @param user The [User] entity to delete.
     * @param accessToken The Bearer access token to blacklist in Redis.
     */
    @Transactional
    override fun deleteAccount(user: User, accessToken: String) {
        blacklistAccessToken(accessToken)
        userRepository.delete(user)
    }

    /**
     * Exchanges a one-time Google authorization code for long-lived offline refresh credentials,
     * linking the user's account to Google Drive.
     *
     * @param user The authenticated [User] linking Google Drive.
     * @param serverAuthCode The one-time authorization code from the client.
     * @return [DriveAccessResponse] indicating successful link or current link status.
     * @throws IllegalArgumentException If the code is expired or invalid.
     * @throws IllegalStateException If no refresh token is returned and Drive is not already linked.
     */
    @Transactional
    override fun linkGoogleDrive(user: User, serverAuthCode: String): DriveAccessResponse {
        try {
            val tokenResponse = GoogleAuthorizationCodeTokenRequest(
                NetHttpTransport(),
                GsonFactory.getDefaultInstance(),
                Constants.GOOGLEAPI_SLASH_TOKEN_URL,
                googleClientId,
                googleClientSecret,
                serverAuthCode,
                ""
            ).execute()

            val googleRefreshToken = tokenResponse.refreshToken

            if (googleRefreshToken != null) {
                user.googleRefreshToken = googleRefreshToken
                user.driveLinked = true
                userRepository.save(user)
                redisTemplate.delete("user:${user.id}")
                return DriveAccessResponse("Google Drive successfully linked!", true)
            } else if (user.driveLinked) {
                return DriveAccessResponse("Google Drive is already linked.", true)
            } else {
                throw IllegalStateException("Failed to retrieve Google Refresh Token. Please disconnect the app in your Google Account settings and try again.")
            }
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid Server Auth Code: ${e.message}")
        }
    }

    /**
     * Generates a signed JWT access token and a hashed refresh token for the user.
     *
     * @param user The [User] entity for whom credentials are created.
     * @return [AuthResponse] containing the unhashed tokens and serialized user data.
     */
    private fun generateAuthResponse(user: User): AuthResponse {
        val accessToken = jwtService.generateAccessToken(user)
        val rawRefreshToken = jwtService.generateRefreshToken()

        val hashedRefreshToken = jwtService.hashToken(rawRefreshToken)

        val newRefreshToken = RefreshToken(
            token = hashedRefreshToken,
            user = user,
            expiryDate = Instant.now().plusMillis(refreshTokenExpirationMs)
        )
        refreshTokenRepository.save(newRefreshToken)

        val userDto = UserDto(
            id = user.id,
            email = user.email,
            fullName = user.fullName,
            profilePicture = user.profilePicture,
            role = user.role
        )

        return AuthResponse(accessToken, rawRefreshToken, userDto)
    }

    /**
     * Stores an access token in the Redis blacklist for its remaining lifespan.
     *
     * @param accessToken The Bearer access token string to invalidate.
     */
    private fun blacklistAccessToken(accessToken: String) {
        try {
            val expirationDate = jwtService.extractExpiration(accessToken)
            val remainingTimeMs = expirationDate.time - System.currentTimeMillis()

            if (remainingTimeMs > 0) {
                redisTemplate.opsForValue().set(
                    "blacklist:$accessToken",
                    "revoked",
                    Duration.ofMillis(remainingTimeMs)
                )
            }
        } catch (e: Exception) {
            // Ignored
        }
    }
}
