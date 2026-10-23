package com.treasure.treasurebackend.config

import jakarta.validation.Validation
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * Global application configuration providing cross-cutting Spring infrastructure beans.
 */
@Configuration
class GlobalConfig {

    /**
     * Provides the Jakarta Bean Validation bootstrap provider bean.
     *
     * @return A new instance of [Validation].
     */
    @Bean
    fun providesValidation(): Validation {
        return Validation()
    }
}
