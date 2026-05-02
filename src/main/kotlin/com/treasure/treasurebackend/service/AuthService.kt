package com.treasure.treasurebackend.service

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.treasure.treasurebackend.dto.AuthResponse
import com.treasure.treasurebackend.dto.UserDto
import com.treasure.treasurebackend.entity.RefreshToken
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.UserStatus
import com.treasure.treasurebackend.repository.RefreshTokenRepository
import com.treasure.treasurebackend.repository.UserRepository
import com.treasure.treasurebackend.security.JwtService
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.util.Collections

@Service
class AuthService(
    private val userRepository: UserRepository,
    private val jwtService: JwtService,
    private val refreshTokenRepository: RefreshTokenRepository,

    // 1. Inject the RedisTemplate we built in RedisConfig
    private val redisTemplate: RedisTemplate<String, Any>,

    @Value("\${google.client-id}")
    private val googleClientId: String,

    @Value("\${jwt.refresh-token-expiration}")
    private val refreshTokenExpirationMs: Long
) {
    private val verifier = GoogleIdTokenVerifier.Builder(NetHttpTransport(), GsonFactory.getDefaultInstance())
        .setAudience(Collections.singletonList(googleClientId))
        .build()

    @Transactional
    fun loginWithGoogle(idTokenString: String): AuthResponse {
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

        if (user == null) {
            user = User(
                email = email,
                providerId = providerId,
                fullName = payload["name"] as String?,
                profilePicture = payload["picture"] as String?
            )
            user = userRepository.save(user)
        }

        if (user.status == UserStatus.BANNED) {
            throw IllegalStateException("This account has been banned.")
        }

        return generateAuthResponse(user)
    }

    @Transactional
    fun refreshSession(oldRefreshToken: String): AuthResponse {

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

        return generateAuthResponse(user)
    }

    @Transactional
    fun logout(refreshToken: String, accessToken: String) {
        // 1. Delete the Refresh Token from PostgreSQL (Prevents future sessions)
        val hashedToken = jwtService.hashToken(refreshToken)
        refreshTokenRepository.deleteByToken(hashedToken)

        blacklistAccessToken(accessToken)
    }

    @Transactional
    fun deleteAccount(user: User, accessToken: String) {
        // 1. Blacklist their current session so they are instantly kicked out
        blacklistAccessToken(accessToken)

        // 2. Delete the user from PostgreSQL
        // Because of cascade = [CascadeType.ALL] on the User entity, this will
        // automatically wipe out their RefreshTokens and WishlistItems!
        userRepository.delete(user)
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