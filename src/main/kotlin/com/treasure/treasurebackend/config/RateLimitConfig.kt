package com.treasure.treasurebackend.config

import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy
import io.github.bucket4j.redis.lettuce.cas.LettuceBasedProxyManager
import io.lettuce.core.RedisClient
import io.lettuce.core.internal.LettuceFactories
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.redis.connection.RedisConnectionFactory
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory
import java.time.Duration

@Configuration
class RateLimitConfig {
    @Bean
    fun providesProxyManager(redisConnectionFactory: RedisConnectionFactory): LettuceBasedProxyManager<ByteArray>{
        //Unwrap Spring's default Lettuce connection
        val lettuceFactory = redisConnectionFactory as LettuceConnectionFactory
        val redisClient=lettuceFactory.nativeClient as RedisClient
// Build the Proxy Manager that Bucket4j will use to talk to Redis
       return LettuceBasedProxyManager.builderFor(redisClient)
            .withExpirationStrategy(ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(Duration.ofSeconds(10)))
            .build()
    }
}