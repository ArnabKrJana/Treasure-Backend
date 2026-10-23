package com.treasure.treasurebackend.security

import com.treasure.treasurebackend.entity.User
import io.jsonwebtoken.Claims
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.security.MessageDigest
import java.util.Base64
import java.util.Date
import java.util.UUID
import javax.crypto.SecretKey

/**
 * Domain service providing cryptographic token operations for the application.
 *
 * Implements HMAC-SHA256 signing and verification for short-lived access tokens,
 * generates random dual-UUID refresh tokens, computes SHA-256 hashes for secure
 * database token storage, and extracts custom claims from signed JWTs.
 *
 * @param secretKeyString Configured base secret key string used to generate the cryptographic HMAC-SHA256 signing key.
 * @property accessTokenExpiration Configured lifespan of generated access tokens in milliseconds.
 */
@Service
class JwtService(
    @Value("\${jwt.secret-key}")
    private val secretKeyString: String,

    @Value("\${jwt.access-token-expiration}")
    private val accessTokenExpiration: Long
) {
    private val secretKey: SecretKey = Keys.hmacShaKeyFor(secretKeyString.toByteArray())

    /**
     * Generates a signed JWT access token for the given user entity.
     *
     * Encodes the user ID as the subject, along with custom claims for user email and role name,
     * signing the payload with the application's HMAC-SHA256 secret key.
     *
     * @param user The [User] entity for whom the access token is generated.
     * @return Compact serialized JWT access token string.
     */
    fun generateAccessToken(user: User): String {
        val token = Jwts.builder()
            .subject(user.id.toString())
            .claim("email", user.email)
            .claim("role", user.role.name)
            .issuedAt(Date(System.currentTimeMillis()))
            .expiration(Date(System.currentTimeMillis() + accessTokenExpiration))
            .signWith(secretKey)
            .compact()

        return token
    }

    /**
     * Generates a cryptographically secure, opaque refresh token composed of two combined random UUIDs.
     *
     * Refresh tokens do not carry user claims and are matched against hashed values in the database.
     *
     * @return 256-bit entropy random token string.
     */
    fun generateRefreshToken(): String {
        return UUID.randomUUID().toString() + "-" + UUID.randomUUID().toString()
    }

    /**
     * Validates whether a given token string has a valid HMAC-SHA256 signature and is not expired.
     *
     * @param token The JWT access token string to validate.
     * @return `true` if the token is properly signed and currently valid, `false` otherwise.
     */
    fun isValidToken(token: String): Boolean {
        return try {
            !isTokenExpired(token)
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Checks if the token's expiration timestamp is before the current system time.
     *
     * @param token The JWT string to evaluate.
     * @return `true` if the token has expired, `false` otherwise.
     */
    fun isTokenExpired(token: String): Boolean {
        return extractAllClaims(token).expiration.before(Date())
    }

    /**
     * Extracts the user database ID stored within the token's `subject` claim.
     *
     * @param token The JWT string from which to extract the user ID.
     * @return The user ID as a [Long].
     */
    fun extractUserId(token: String): Long {
        return extractAllClaims(token).subject.toLong()
    }

    /**
     * Parses and cryptographically verifies the token, returning its decoded claims payload.
     *
     * @param token The signed JWT string.
     * @return The parsed [Claims] instance.
     */
    private fun extractAllClaims(token: String): Claims {
        val jwtParser = Jwts.parser().verifyWith(secretKey).build()
        return jwtParser.parseSignedClaims(token).payload
    }

    /**
     * Computes a SHA-256 cryptographic digest of the provided token string and encodes it in Base64.
     *
     * Used to store irreversible hash representations of refresh tokens in persistent database tables.
     *
     * @param token The raw token string to hash.
     * @return Base64-encoded SHA-256 hash string.
     */
    fun hashToken(token: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(token.toByteArray())
        return Base64.getEncoder().encodeToString(bytes)
    }

    /**
     * Extracts the expiration [Date] claim from the provided JWT token.
     *
     * @param token The JWT access token string.
     * @return The expiration [Date] embedded in the token.
     */
    fun extractExpiration(token: String): Date {
        return extractAllClaims(token).expiration
    }
}
