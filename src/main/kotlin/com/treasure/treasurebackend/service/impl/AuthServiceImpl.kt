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

): AuthService {
    private val verifier = GoogleIdTokenVerifier.Builder(NetHttpTransport(), GsonFactory.getDefaultInstance())
        .setAudience(Collections.singletonList(googleClientId))
        .build()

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
                // role defaults to Role.USER in your entity
            )
            isNewOrUpdated = true
        }

        // If this is the boss logging in, and they aren't an admin yet, promote them!
        if (email == superAdminEmail && user.role != Role.ADMIN) {
            user.role = Role.ADMIN
            isNewOrUpdated = true
        }

        // Only save if it's a brand new user OR if we just promoted them to Admin
        if (isNewOrUpdated) {
            user = userRepository.save(user)
        }

        if (user.status == UserStatus.BANNED) {
            throw IllegalStateException("This account has been banned.")
        }

        return generateAuthResponse(user)
    }

    @Transactional
   override fun refreshSession(oldRefreshToken: String,oldAccessToken: String?): AuthResponse {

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
// Blacklist the old access token so it can't be used again!
        if (!oldAccessToken.isNullOrBlank()) {
            blacklistAccessToken(oldAccessToken)
        }
        return generateAuthResponse(user)
    }

    @Transactional
    override fun logout(refreshToken: String, accessToken: String) {
        // 1. Delete the Refresh Token from PostgreSQL (Prevents future sessions)
        val hashedToken = jwtService.hashToken(refreshToken)
        refreshTokenRepository.deleteByToken(hashedToken)

        blacklistAccessToken(accessToken)
    }

    @Transactional
    override fun deleteAccount(user: User, accessToken: String) {
        // 1. Blacklist their current session so they are instantly kicked out
        blacklistAccessToken(accessToken)

        // 2. Delete the user from PostgreSQL
        // Because of cascade = [CascadeType.ALL] on the User entity, this will
        // automatically wipe out their RefreshTokens and WishlistItems!
        userRepository.delete(user)
    }


    @Transactional
   override fun linkGoogleDrive(user: User, serverAuthCode: String): DriveAccessResponse {
        try {
            // Exchange the one-time code for the permanent tokens
            val tokenResponse = GoogleAuthorizationCodeTokenRequest(
                NetHttpTransport(),
                GsonFactory.getDefaultInstance(),
                Constants.GOOGLEAPI_SLASH_TOKEN_URL,
                googleClientId,
                googleClientSecret,
                serverAuthCode,
                Constants.GOOGLEAPI_SLASH_OAUTH2PLAYGROUND // CRITICAL: Must be an empty string "" for Android Native flows!
            ).execute()

            // Extract the permanent Refresh Token
            val googleRefreshToken = tokenResponse.refreshToken

            // Google only sends the refresh token the FIRST time the user consents.
            // If they are re-linking, we might not get a new one, but if we do, save it.
            if (googleRefreshToken != null) {
                user.googleRefreshToken = googleRefreshToken
                user.driveLinked = true
                userRepository.save(user)
                redisTemplate.delete("user:${user.id}")
                return DriveAccessResponse("Google Drive successfully linked!", true)
            } else if (user.driveLinked) {
                // They didn't get a new token, but they are already linked in our database
                return DriveAccessResponse("Google Drive is already linked.", true)
            } else {
                // Edge case: No token returned, and not linked in DB.
                // This usually means they need to revoke and re-grant consent in their Google Account.
                throw IllegalStateException("Failed to retrieve Google Refresh Token. Please disconnect the app in your Google Account settings and try again.")
            }
        } catch (e: Exception) {
            // If the code is expired or invalid, Google throws an exception
            throw IllegalArgumentException("Invalid Server Auth Code: ${e.message}")
        }
    }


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
            // Token is already expired or malformed
        }
    }
}