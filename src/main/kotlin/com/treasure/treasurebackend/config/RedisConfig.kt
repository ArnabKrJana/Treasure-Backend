package com.treasure.treasurebackend.config


import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.redis.connection.RedisConnectionFactory
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer
import org.springframework.data.redis.serializer.StringRedisSerializer
import tools.jackson.databind.ObjectMapper
import tools.jackson.module.kotlin.jacksonObjectMapper

@Configuration
class RedisConfig {

    @Bean
    fun redisTemplate(connectionFactory: RedisConnectionFactory): RedisTemplate<String, Any> {
        val template = RedisTemplate<String, Any>()

        // 1. Establish the "telephone line" to your Redis Docker container
        template.connectionFactory = connectionFactory

        // 2. Configure the Object Mapper for Kotlin
        // jacksonObjectMapper() is a special Spring/Kotlin function that automatically
        // registers the Kotlin module. This prevents crashes when Redis tries to convert
        // JSON back into Kotlin Data Classes.
        val mapper: ObjectMapper = jacksonObjectMapper()


        val jsonSerializer = GenericJacksonJsonRedisSerializer(mapper)

        // TRANSLATOR 1: Keys (The labels on the folders)
        // Saved as plain strings for easy debugging (e.g., "blacklist:token_abc")
        template.keySerializer = StringRedisSerializer()

        // TRANSLATOR 2: Values (The actual data)
        // Uses the new GenericJacksonJsonRedisSerializer to save readable JSON
        template.valueSerializer = jsonSerializer

        // (Best Practice) Also set the Hash serializers just in case you use Redis Hashes later
        template.hashKeySerializer = StringRedisSerializer()
        template.hashValueSerializer = jsonSerializer

        return template
    }
}