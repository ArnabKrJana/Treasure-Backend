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

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
class SecurityConfig(
    private val jwtAuthFilter: JwtAuthenticationFilter
) {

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
                // 🟢 PUBLIC ENDPOINTS (No token required)
                // Since context-path is /api/v1 globally, we only match the route after it.
                auth.requestMatchers("/auth/**").permitAll()

                // Allow load balancers to check if the server is alive
                auth.requestMatchers("/actuator/health").permitAll()
                // 🟢 SWAGGER UI ENDPOINTS
                auth.requestMatchers(
                    "/v3/api-docs",          // Exact match for the JSON
                    "/v3/api-docs.yaml",     // Exact match for the YAML
                    "/v3/api-docs/**",       // Anything under api-docs
                    "/swagger-ui/**",        // The HTML pages and CSS
                    "/swagger-ui.html"       // The root HTML page
                ).permitAll()
                auth.dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                // Require Admin privileges to see metrics, heapdumps, or detailed health
                auth.requestMatchers("/actuator/**").hasAuthority("admin:view_stats")

                // 🟡 SECURE ENDPOINTS (Token required for everything else like Wishlist, Admin, User, etc.)
                // Note: Admin routes are protected dynamically by @PreAuthorize annotations on the controllers!
                auth.anyRequest().authenticated()
            }
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter::class.java)
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
            .build()
    }
}