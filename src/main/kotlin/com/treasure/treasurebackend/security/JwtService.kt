package com.treasure.treasurebackend.security

import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import javax.crypto.SecretKey
import com.treasure.treasurebackend.entity.User
import io.jsonwebtoken.Claims
import java.security.MessageDigest
import java.util.Base64
import java.util.Date
import java.util.UUID

@Service
class JwtService(
    @Value("\${jwt.secret-key}")
    private val secretKeyString: String,

    @Value("\${jwt.access-token-expiration}")
    private val accessTokenExpiration: Long
) {
    //secretKeyString into a cryptographic HMAC SHA-256 key
    private val secretKey: SecretKey = Keys.hmacShaKeyFor(secretKeyString.toByteArray())

    fun generateAccessToken(user: User): String {
        val token = Jwts.builder()
            .subject(user.id.toString()) //database ID as main subject
            .claim("email", user.email)
            .claim("role", user.role.name) // Useful for Admin checks later
            .issuedAt(Date(System.currentTimeMillis()))
            .expiration(Date(System.currentTimeMillis() + accessTokenExpiration))
            .signWith(secretKey)
            .compact()

        return token
    }

    /*
     A Refresh Token does NOT need to be a JWT.
     Since we only use it to check the database hash, an opaque, cryptographically
     secure random UUID is much safer and faster to process.
     */
    fun generateRefreshToken(): String {
        return UUID.randomUUID().toString() + "-" + UUID.randomUUID().toString()
    }

    fun isValidToken(token: String): Boolean {
        // isSignedByMe && isTokenExpired
        return try {
            !isTokenExpired(token)
        } catch (e: Exception) {
            // If it's tampered with, malformed, or expired, JJWT throws an exception.
            false
        }
    }

    fun isTokenExpired(token: String): Boolean {
        return extractAllClaims(token).expiration.before(Date())
    }

    fun extractUserId(token: String): Long {
        return extractAllClaims(token).subject.toLong()
    }

    private fun extractAllClaims(token: String): Claims {
        val jwtParser = Jwts.parser().verifyWith(secretKey).build()
        return jwtParser.parseSignedClaims(token).payload
    }

    fun hashToken(token: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(token.toByteArray())
        return Base64.getEncoder().encodeToString(bytes)
    }
    fun extractExpiration(token: String): Date {
        return extractAllClaims(token).expiration
    }

}