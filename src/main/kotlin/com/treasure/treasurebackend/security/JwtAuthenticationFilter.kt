package com.treasure.treasurebackend.security

import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.UserStatus
import com.treasure.treasurebackend.repository.UserRepository
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.repository.findByIdOrNull
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import java.time.Duration

/**
 * Servlet filter executing once per request to intercept HTTP calls, validate JWT access tokens,
 * check token revocation blacklists, and hydrate the Spring Security authentication context.
 *
 * Checks incoming `Authorization` headers for Bearer tokens. Valid tokens are parsed to extract
 * the user identifier, cached in Redis for performance, checked for account ban status, and mapped
 * to Spring Security granted authorities.
 *
 * @property jwtService Cryptographic utility service for verifying token signatures and parsing claims.
 * @property userRepository Database repository for resolving user entity instances on cache misses.
 * @property redisTemplate Redis operations template for managing blacklisted tokens and user session caching.
 */
@Component
class JwtAuthenticationFilter(
    private val jwtService: JwtService,
    private val userRepository: UserRepository,
    private val redisTemplate: RedisTemplate<String, Any>
) : OncePerRequestFilter() {

    /**
     * Inspects the incoming HTTP request for a valid JWT Bearer token, enforces revocation checks,
     * resolves the user principal, and sets authentication details in the [SecurityContextHolder].
     *
     * @param request The incoming [HttpServletRequest] being processed.
     * @param response The [HttpServletResponse] to write error responses to if authentication fails.
     * @param filterChain The [FilterChain] allowing invocation of downstream servlet filters.
     */
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val authHeader = request.getHeader("Authorization")

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response)
            return
        }

        val accessToken = authHeader.substringAfter("Bearer ")

        val isBlacklisted = redisTemplate.hasKey("blacklist:$accessToken") == true
        if (isBlacklisted) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Token has been revoked.")
            return
        }

        if (jwtService.isValidToken(accessToken)) {
            val userId = jwtService.extractUserId(accessToken)
            val cacheKey = "user:$userId"

            var user = redisTemplate.opsForValue().get(cacheKey) as? User

            if (user == null) {
                user = userRepository.findByIdOrNull(userId)

                if (user != null) {
                    redisTemplate.opsForValue().set(
                        cacheKey,
                        user,
                        Duration.ofMinutes(15)
                    )
                }
            }

            if (user != null) {
                if (user.status == UserStatus.BANNED) {
                    response.sendError(HttpServletResponse.SC_FORBIDDEN, "This account is banned.")
                    return
                }

                val authorities = user.role.authorities.map { SimpleGrantedAuthority(it) }

                val authToken = UsernamePasswordAuthenticationToken(
                    user,
                    null,
                    authorities
                )
                authToken.details = WebAuthenticationDetailsSource().buildDetails(request)
                SecurityContextHolder.getContext().authentication = authToken
            }
        }

        filterChain.doFilter(request, response)
    }
}
