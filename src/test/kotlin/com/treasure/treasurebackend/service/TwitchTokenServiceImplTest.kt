package com.treasure.treasurebackend.service

import com.treasure.treasurebackend.client.TwitchAuthClient
import com.treasure.treasurebackend.dto.TwitchTokenResponse
import com.treasure.treasurebackend.service.impl.TwitchTokenServiceImpl
import com.treasure.treasurebackend.util.Constants
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.ValueOperations
import java.time.Duration
import kotlin.test.assertEquals

class TwitchTokenServiceImplTest {

    private val twitchAuthClient: TwitchAuthClient = mockk()
    private val redisTemplate: StringRedisTemplate = mockk()
    private val valueOps: ValueOperations<String, String> = mockk(relaxed = true)

    private lateinit var service: TwitchTokenServiceImpl

    @BeforeEach
    fun setUp() {
        every { redisTemplate.opsForValue() } returns valueOps
        service = TwitchTokenServiceImpl(
            twitchAuthClient = twitchAuthClient,
            redisTemplate = redisTemplate,
            clientId = "twitch-client-id",
            clientSecret = "twitch-client-secret"
        )
    }

    @Test
    fun `getValidAccessToken returns cached Redis token without calling Twitch API`() {
        every { valueOps.get(Constants.REDIS_TWITCH_TOKEN_KEY) } returns "cached-twitch-token"

        val token = service.getValidAccessToken()

        assertEquals("cached-twitch-token", token)
        verify(exactly = 0) { twitchAuthClient.getAccessToken(any(), any(), any()) }
    }

    @Test
    fun `getValidAccessToken fetches from Twitch and caches with 1-hour safety buffer on cache miss`() {
        every { valueOps.get(Constants.REDIS_TWITCH_TOKEN_KEY) } returns null
        every {
            twitchAuthClient.getAccessToken("twitch-client-id", "twitch-client-secret")
        } returns TwitchTokenResponse(
            accessToken = "fresh-twitch-token",
            expiresIn = 7200L,
            tokenType = "bearer"
        )

        val token = service.getValidAccessToken()

        assertEquals("fresh-twitch-token", token)
        verify(exactly = 1) {
            valueOps.set(
                Constants.REDIS_TWITCH_TOKEN_KEY,
                "fresh-twitch-token",
                Duration.ofSeconds(3600L)
            )
        }
    }
}
