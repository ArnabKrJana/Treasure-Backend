package com.treasure.treasurebackend.config

import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy
import io.github.bucket4j.redis.lettuce.cas.LettuceBasedProxyManager
import io.lettuce.core.RedisClient
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.redis.connection.RedisConnectionFactory
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory
import java.time.Duration

/**
 * Spring configuration providing Bucket4j distributed rate limiting beans backed by Redis.
 */
@Configuration
class RateLimitConfig {

    /**
     * Builds the Bucket4j [LettuceBasedProxyManager] using the native Lettuce Redis client
     * extracted from Spring's [RedisConnectionFactory].
     *
     * Configures a key expiration strategy that retains rate limit state in Redis for up to
     * 10 seconds of bucket refill duration.
     *
     * @param redisConnectionFactory The Spring [RedisConnectionFactory] bean.
     * @return Configured [LettuceBasedProxyManager] for distributed bucket operations.
     */
    @Bean
    fun providesProxyManager(redisConnectionFactory: RedisConnectionFactory): LettuceBasedProxyManager<ByteArray> {
        val lettuceFactory = redisConnectionFactory as LettuceConnectionFactory
        val redisClient = lettuceFactory.nativeClient as RedisClient

        return LettuceBasedProxyManager.builderFor(redisClient)
            .withExpirationStrategy(ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(Duration.ofSeconds(10)))
            .build()
    }
}
