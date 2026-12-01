package com.treasure.treasurebackend.unit

import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.Role
import com.treasure.treasurebackend.security.JwtService
import io.jsonwebtoken.ExpiredJwtException
import org.junit.jupiter.api.Test
import java.security.MessageDigest
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class JwtServiceTest {

    private val testSecret = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970"
    private val otherSecret = "70596B5667536450624B2B4728443F412F7838753572326E586A556652634E40"

    private fun sampleUser(id: Long = 42L) = User(
        id = id,
        email = "player@treasure.dev",
        role = Role.USER
    )

    @Test
    fun `generateAccessToken creates valid JWT containing userId and future expiration`() {
        val jwtService = JwtService(testSecret, accessTokenExpiration = 60_000L)
        val user = sampleUser(id = 99L)

        val token = jwtService.generateAccessToken(user)

        assertEquals(3, token.split(".").size)
        assertTrue(jwtService.isValidToken(token))
        assertFalse(jwtService.isTokenExpired(token))
        assertEquals(99L, jwtService.extractUserId(token))
        assertTrue(jwtService.extractExpiration(token).time > System.currentTimeMillis())
    }

    @Test
    fun `isValidToken returns false for expired token`() {
        val jwtService = JwtService(testSecret, accessTokenExpiration = -1_000L)
        val expiredToken = jwtService.generateAccessToken(sampleUser())

        assertFalse(jwtService.isValidToken(expiredToken))
    }

    @Test
    fun `isTokenExpired throws ExpiredJwtException when JJWT parses expired token`() {
        val jwtService = JwtService(testSecret, accessTokenExpiration = -1_000L)
        val expiredToken = jwtService.generateAccessToken(sampleUser())

        assertFailsWith<ExpiredJwtException> {
            jwtService.isTokenExpired(expiredToken)
        }
    }

    @Test
    fun `isValidToken returns false when token is signed with a different secret`() {
        val issuerService = JwtService(testSecret, accessTokenExpiration = 60_000L)
        val verifierService = JwtService(otherSecret, accessTokenExpiration = 60_000L)

        val token = issuerService.generateAccessToken(sampleUser())

        assertFalse(verifierService.isValidToken(token))
    }

    @Test
    fun `isValidToken returns false when token payload is tampered`() {
        val jwtService = JwtService(testSecret, accessTokenExpiration = 60_000L)
        val parts = jwtService.generateAccessToken(sampleUser()).split(".")
        val tamperedPayload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"sub":"1","role":"ADMIN"}""".toByteArray())
        val tamperedToken = "${parts[0]}.$tamperedPayload.${parts[2]}"

        assertFalse(jwtService.isValidToken(tamperedToken))
    }

    @Test
    fun `isValidToken returns false for malformed or blank token`() {
        val jwtService = JwtService(testSecret, accessTokenExpiration = 60_000L)

        assertFalse(jwtService.isValidToken(""))
        assertFalse(jwtService.isValidToken("not-a-jwt-token"))
    }

    @Test
    fun `generateRefreshToken returns unique dual-UUID strings`() {
        val jwtService = JwtService(testSecret, accessTokenExpiration = 60_000L)

        val token1 = jwtService.generateRefreshToken()
        val token2 = jwtService.generateRefreshToken()

        assertTrue(token1.isNotBlank())
        assertEquals(73, token1.length) // 36-char UUID + "-" + 36-char UUID
        assertNotEquals(token1, token2)
    }

    @Test
    fun `hashToken returns deterministic SHA-256 Base64 digest distinct from raw token`() {
        val jwtService = JwtService(testSecret, accessTokenExpiration = 60_000L)
        val rawToken = "my-refresh-token-value"

        val hash1 = jwtService.hashToken(rawToken)
        val hash2 = jwtService.hashToken(rawToken)
        val otherHash = jwtService.hashToken("different-token")

        val expected = Base64.getEncoder().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(rawToken.toByteArray())
        )

        assertEquals(expected, hash1)
        assertEquals(hash1, hash2)
        assertNotEquals(rawToken, hash1)
        assertNotEquals(hash1, otherHash)
    }
}
