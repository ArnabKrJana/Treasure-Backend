package com.treasure.treasurebackend.service

import com.treasure.treasurebackend.entity.RefreshToken
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.Role
import com.treasure.treasurebackend.entity.enums.UserStatus
import com.treasure.treasurebackend.repository.RefreshTokenRepository
import com.treasure.treasurebackend.repository.UserRepository
import com.treasure.treasurebackend.security.JwtService
import com.treasure.treasurebackend.service.impl.AuthServiceImpl
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.redis.core.ValueOperations
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AuthServiceImplTest {

    private val userRepository: UserRepository = mockk()
    private val refreshTokenRepository: RefreshTokenRepository = mockk()
    private val redisTemplate: RedisTemplate<String, Any> = mockk()
    private val valueOps: ValueOperations<String, Any> = mockk(relaxed = true)

    // Real JwtService ensures token signing, hashing, and expiration parsing are authentic
    private val jwtService = JwtService(
        secretKeyString = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970",
        accessTokenExpiration = 900_000L
    )

    private lateinit var authService: AuthServiceImpl

    @BeforeEach
    fun setUp() {
        every { redisTemplate.opsForValue() } returns valueOps
        authService = AuthServiceImpl(
            userRepository = userRepository,
            jwtService = jwtService,
            refreshTokenRepository = refreshTokenRepository,
            redisTemplate = redisTemplate,
            googleClientId = "test-google-client-id",
            refreshTokenExpirationMs = 604_800_000L,
            googleClientSecret = "test-google-secret",
            superAdminEmail = "root@treasure.dev"
        )
    }

    @Test
    fun `refreshSession throws IllegalArgumentException when refresh token hash is not found`() {
        every { refreshTokenRepository.findByToken(any()) } returns null

        assertFailsWith<IllegalArgumentException> {
            authService.refreshSession("unknown-refresh-token", null)
        }
    }

    @Test
    fun `refreshSession deletes expired token and rejects refresh`() {
        val user = User(id = 7L, email = "user@treasure.dev", status = UserStatus.ACTIVE)
        val expiredToken = RefreshToken(
            id = 1L,
            token = jwtService.hashToken("expired-raw"),
            user = user,
            expiryDate = Instant.now().minusSeconds(60)
        )
        every { refreshTokenRepository.findByToken(expiredToken.token) } returns expiredToken
        every { refreshTokenRepository.delete(expiredToken) } just runs

        assertFailsWith<IllegalArgumentException> {
            authService.refreshSession("expired-raw", null)
        }

        verify(exactly = 1) { refreshTokenRepository.delete(expiredToken) }
        verify(exactly = 0) { refreshTokenRepository.save(any()) }
    }

    @Test
    fun `refreshSession deletes all tokens for banned user and throws IllegalStateException`() {
        val bannedUser = User(id = 8L, email = "banned@treasure.dev", status = UserStatus.BANNED)
        val storedToken = RefreshToken(
            id = 2L,
            token = jwtService.hashToken("valid-raw"),
            user = bannedUser,
            expiryDate = Instant.now().plusSeconds(3600)
        )
        every { refreshTokenRepository.findByToken(storedToken.token) } returns storedToken
        every { refreshTokenRepository.deleteByUser(bannedUser) } just runs

        assertFailsWith<IllegalStateException> {
            authService.refreshSession("valid-raw", null)
        }

        verify(exactly = 1) { refreshTokenRepository.deleteByUser(bannedUser) }
        verify(exactly = 0) { refreshTokenRepository.save(any()) }
    }

    @Test
    fun `refreshSession rotates tokens and blacklists old unexpired access token in Redis`() {
        val user = User(id = 9L, email = "active@treasure.dev", fullName = "Player", role = Role.USER)
        val oldRawRefresh = "old-raw-refresh"
        val oldAccess = jwtService.generateAccessToken(user)
        val storedToken = RefreshToken(
            id = 3L,
            token = jwtService.hashToken(oldRawRefresh),
            user = user,
            expiryDate = Instant.now().plusSeconds(3600)
        )
        val savedTokenSlot = slot<RefreshToken>()

        every { refreshTokenRepository.findByToken(storedToken.token) } returns storedToken
        every { refreshTokenRepository.delete(storedToken) } just runs
        every { refreshTokenRepository.save(capture(savedTokenSlot)) } answers { firstArg() }

        val response = authService.refreshSession(oldRawRefresh, oldAccess)

        verify(exactly = 1) { refreshTokenRepository.delete(storedToken) }
        verify(exactly = 1) {
            valueOps.set(
                "blacklist:$oldAccess",
                "revoked",
                match<Duration> { it.toMillis() > 0 && it.toMillis() <= 900_000L }
            )
        }
        assertNotEquals(oldRawRefresh, response.refreshToken)
        assertEquals(jwtService.hashToken(response.refreshToken), savedTokenSlot.captured.token)
        assertTrue(jwtService.isValidToken(response.accessToken))
        assertEquals(9L, response.user.id)
    }

    @Test
    fun `logout deletes hashed refresh token and blacklists access token`() {
        val user = User(id = 12L, email = "logout@treasure.dev")
        val accessToken = jwtService.generateAccessToken(user)
        val refreshToken = "session-refresh-token"
        val hashed = jwtService.hashToken(refreshToken)

        every { refreshTokenRepository.deleteByToken(hashed) } just runs

        authService.logout(refreshToken, accessToken)

        verify(exactly = 1) { refreshTokenRepository.deleteByToken(hashed) }
        verify(exactly = 1) {
            valueOps.set("blacklist:$accessToken", "revoked", any<Duration>())
        }
    }

    @Test
    fun `deleteAccount blacklists active access token and deletes user`() {
        val user = User(id = 15L, email = "bye@treasure.dev")
        val accessToken = jwtService.generateAccessToken(user)

        every { userRepository.delete(user) } just runs

        authService.deleteAccount(user, accessToken)

        verify(exactly = 1) {
            valueOps.set("blacklist:$accessToken", "revoked", any<Duration>())
        }
        verify(exactly = 1) { userRepository.delete(user) }
    }
}
