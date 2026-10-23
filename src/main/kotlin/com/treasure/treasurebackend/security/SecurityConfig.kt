package com.treasure.treasurebackend.security

import jakarta.servlet.DispatcherType
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter

/**
 * Spring Security configuration establishing application web security, route authorization policies,
 * session creation parameters, and custom filter ordering.
 *
 * Configures stateless session management, public vs. authenticated endpoint access rules,
 * OpenAPI/Swagger UI availability, Actuator security, and attaches [JwtAuthenticationFilter].
 *
 * @property jwtAuthFilter The custom filter for parsing, validating, and establishing JWT authentication contexts.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
class SecurityConfig(
    private val jwtAuthFilter: JwtAuthenticationFilter
) {

    /**
     * Configures the [SecurityFilterChain] bean that defines the HTTP security rules for the application.
     *
     * Disables CSRF, sets session creation policy to stateless, registers custom 401 Unauthorized handling,
     * permits anonymous access to authentication routes, health probes, Swagger docs, and asynchronous dispatches,
     * restricts sensitive Actuator metrics to the `admin:view_stats` authority, and requires authentication for all other requests.
     *
     * @param http The [HttpSecurity] configuration builder.
     * @return The configured [SecurityFilterChain] instance.
     */
    @Bean
    fun providesSecurityFilterChain(http: HttpSecurity): SecurityFilterChain {
        return http
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .exceptionHandling { exceptions ->
                exceptions.authenticationEntryPoint { _, response, _ ->
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Token expired or missing")
                }
            }
            .authorizeHttpRequests { auth ->
                auth.requestMatchers("/auth/**").permitAll()
                auth.requestMatchers("/actuator/health").permitAll()
                auth.requestMatchers(
                    "/v3/api-docs",
                    "/v3/api-docs.yaml",
                    "/v3/api-docs/**",
                    "/swagger-ui/**",
                    "/swagger-ui.html"
                ).permitAll()
                auth.dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                auth.requestMatchers("/actuator/**").hasAuthority("admin:view_stats")
                auth.anyRequest().authenticated()
            }
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter::class.java)
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
            .build()
    }
}
