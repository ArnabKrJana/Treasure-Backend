package com.treasure.treasurebackend.config

import jakarta.validation.Validation
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class GlobalConfig {

    @Bean
    fun providesValidation(): Validation{
        return Validation()
    }


}