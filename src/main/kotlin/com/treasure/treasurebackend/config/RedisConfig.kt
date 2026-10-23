package com.treasure.treasurebackend.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.redis.connection.RedisConnectionFactory
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer
import org.springframework.data.redis.serializer.StringRedisSerializer
import tools.jackson.databind.ObjectMapper
import tools.jackson.module.kotlin.jacksonObjectMapper

/**
 * Spring Data Redis configuration providing customized serialization templates.
 */
@Configuration
class RedisConfig {

    /**
     * Configures the primary [RedisTemplate] for storing session caches, blacklisted tokens, and domain entities.
     *
     * Serializes keys and hash keys as UTF-8 strings via [StringRedisSerializer], and serializes values and hash values
     * as structured JSON via [GenericJacksonJsonRedisSerializer] with Kotlin module support.
     *
     * @param connectionFactory The [RedisConnectionFactory] injected by Spring Boot autoconfiguration.
     * @return Configured [RedisTemplate] mapping string keys to arbitrary object values.
     */
    @Bean
    fun redisTemplate(connectionFactory: RedisConnectionFactory): RedisTemplate<String, Any> {
        val template = RedisTemplate<String, Any>()
        template.connectionFactory = connectionFactory

        val mapper: ObjectMapper = jacksonObjectMapper()
        val jsonSerializer = GenericJacksonJsonRedisSerializer(mapper)

        template.keySerializer = StringRedisSerializer()
        template.valueSerializer = jsonSerializer

        template.hashKeySerializer = StringRedisSerializer()
        template.hashValueSerializer = jsonSerializer

        return template
    }
}
