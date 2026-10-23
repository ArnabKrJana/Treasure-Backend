package com.treasure.treasurebackend.config

import com.treasure.treasurebackend.interceptor.RateLimitInterceptor
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Spring Web MVC configuration for registering custom web interceptors.
 *
 * @property rateLimitInterceptor The interceptor enforcing distributed Bucket4j rate limits.
 */
@Configuration
class WebMvcConfig(
    private val rateLimitInterceptor: RateLimitInterceptor
) : WebMvcConfigurer {

    /**
     * Registers application interceptors with the Spring MVC [InterceptorRegistry], binding
     * rate limiting to specific resource path patterns.
     *
     * @param registry The Spring MVC interceptor registry.
     */
    override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(rateLimitInterceptor)
            .addPathPatterns(
                "/games/search",
                "/games/deals",
                "/games/platforms/**",
                "/auth/**"
            )
    }
}
