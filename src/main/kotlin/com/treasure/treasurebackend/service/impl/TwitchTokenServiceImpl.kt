package com.treasure.treasurebackend.service.impl

import com.treasure.treasurebackend.client.TwitchAuthClient
import com.treasure.treasurebackend.service.TwitchTokenService
import com.treasure.treasurebackend.util.Constants
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service
import java.time.Duration

/**
 * Concrete implementation of [TwitchTokenService] handling OAuth2 client credentials
 * token acquisition, proactive expiration buffering, and Redis caching.
 *
 * @property twitchAuthClient Feign/HTTP client for Twitch OAuth2 token endpoints.
 * @property redisTemplate Template for caching and querying the access token in Redis.
 * @property clientId Configured Twitch/IGDB application client ID.
 * @property clientSecret Configured Twitch/IGDB application client secret.
 */
@Service
class TwitchTokenServiceImpl(
    private val twitchAuthClient: TwitchAuthClient,
    private val redisTemplate: StringRedisTemplate,
    @Value("\${twitch.client-id}") private val clientId: String,
    @Value("\${twitch.client-secret}") private val clientSecret: String
) : TwitchTokenService {

    /**
     * Obtains an active OAuth2 Bearer token, checking Redis RAM cache first before
     * invoking the Twitch token endpoint.
     *
     * Subtracts a 1-hour safety buffer (3600 seconds) from the returned token TTL before saving
     * into Redis to ensure requests never execute against an expired token.
     *
     * @return The active OAuth2 Bearer access token string.
     */
    override fun getValidAccessToken(): String {
        val cachedToken = redisTemplate.opsForValue().get(Constants.REDIS_TWITCH_TOKEN_KEY)
        if (cachedToken != null) {
            return cachedToken
        }

        val response = twitchAuthClient.getAccessToken(clientId, clientSecret)

        val safeExpiration = Duration.ofSeconds(response.expiresIn - 3600)

        redisTemplate.opsForValue().set(
            Constants.REDIS_TWITCH_TOKEN_KEY,
            response.accessToken,
            safeExpiration
        )

        return response.accessToken
    }
}
