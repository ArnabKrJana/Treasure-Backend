package com.treasure.treasurebackend.service.impl

import com.treasure.treasurebackend.client.TwitchAuthClient
import com.treasure.treasurebackend.service.TwitchTokenService
import com.treasure.treasurebackend.util.Constants
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service
import java.time.Duration

@Service
class TwitchTokenServiceImpl(
    private val twitchAuthClient: TwitchAuthClient,
    private val redisTemplate: StringRedisTemplate, // Redis handles our caching
    @Value("\${twitch.client-id}") private val clientId: String,
    @Value("\${twitch.client-secret}") private val clientSecret: String
): TwitchTokenService {
    override fun getValidAccessToken(): String {
        // 1. Try to get the token from Redis RAM (Instant)
        val cachedToken = redisTemplate.opsForValue().get(Constants.REDIS_TWITCH_TOKEN_KEY)
        if (cachedToken != null) {
            return cachedToken
        }

        // 2. Cache Miss: Token expired or doesn't exist. Fetch a new one.
        val response = twitchAuthClient.getAccessToken(clientId, clientSecret)

        // 3. Save to Redis.
        // We subtract a 1-hour buffer (3600 seconds) from expires_in to ensure
        // we NEVER accidentally use a token the exact second it dies.
        val safeExpiration = Duration.ofSeconds(response.expiresIn - 3600)

        redisTemplate.opsForValue().set(
            Constants.REDIS_TWITCH_TOKEN_KEY,
            response.accessToken,
            safeExpiration
        )

        return response.accessToken
    }
}