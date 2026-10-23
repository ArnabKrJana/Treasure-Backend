package com.treasure.treasurebackend.config

import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.security.SecurityRequirement
import io.swagger.v3.oas.models.security.SecurityScheme
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * Spring configuration defining the OpenAPI 3.0 specification metadata and Swagger UI security components.
 */
@Configuration
class SwaggerConfig {

    /**
     * Configures the application's root [OpenAPI] bean, including API title, description,
     * semantic version, and global JWT Bearer authentication scheme requirements.
     *
     * @return Fully configured [OpenAPI] instance.
     */
    @Bean
    fun customOpenAPI(): OpenAPI {
        val securitySchemeName = "BearerAuth"

        return OpenAPI()
            .info(
                Info().title("Treasure API")
                    .description("Auto-generated API documentation for the Treasure Backend")
                    .version("1.0")
            )
            .addSecurityItem(SecurityRequirement().addList(securitySchemeName))
            .components(
                Components().addSecuritySchemes(
                    securitySchemeName,
                    SecurityScheme()
                        .name(securitySchemeName)
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                )
            )
    }
}
