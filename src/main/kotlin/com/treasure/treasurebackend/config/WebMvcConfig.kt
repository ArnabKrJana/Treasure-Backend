package com.treasure.treasurebackend.config

import com.treasure.treasurebackend.interceptor.RateLimitInterceptor
import org.springframework.beans.factory.annotation.Configurable
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@Configuration
class WebMvcConfig(
    private val rateLimitInterceptor: RateLimitInterceptor
): WebMvcConfigurer{
    override fun addInterceptors(registry: InterceptorRegistry) {
        // Target only the heavy ITAD endpoints
        registry.addInterceptor(rateLimitInterceptor)
            .addPathPatterns(
                "/games/search",
                "/games/deals",
                "/games/platforms/**",
                "/auth/**"
            )
    }
}