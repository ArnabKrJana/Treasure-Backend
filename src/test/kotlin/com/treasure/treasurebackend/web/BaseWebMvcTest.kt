package com.treasure.treasurebackend.web

import com.treasure.treasurebackend.interceptor.RateLimitInterceptor
import com.treasure.treasurebackend.repository.UserRepository
import com.treasure.treasurebackend.security.JwtAuthenticationFilter
import com.treasure.treasurebackend.security.JwtService
import com.treasure.treasurebackend.security.SecurityConfig
import org.junit.jupiter.api.BeforeEach
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Import
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc

@Import(SecurityConfig::class, JwtAuthenticationFilter::class, JwtService::class)
abstract class BaseWebMvcTest {

    @Autowired
    protected lateinit var mockMvc: MockMvc

    @Autowired
    protected lateinit var jwtService: JwtService

    @MockitoBean
    protected lateinit var userRepository: UserRepository

    @MockitoBean
    protected lateinit var redisTemplate: RedisTemplate<String, Any>

    @MockitoBean
    protected lateinit var rateLimitInterceptor: RateLimitInterceptor

    @BeforeEach
    fun allowRateLimiterByDefault() {
        Mockito.doReturn(true)
            .`when`(rateLimitInterceptor)
            .preHandle(anyKotlin(), anyKotlin(), anyKotlin())
    }

    @Suppress("UNCHECKED_CAST")
    protected fun <T> anyKotlin(): T {
        Mockito.any<T>()
        return null as T
    }
}
