package com.treasure.treasurebackend.security

import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.Role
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

@Component
class JwtAuthenticationFilter(
    private val jwtService: JwtService,
    private val userRepository: UserRepository,
    private val redisTemplate: RedisTemplate<String, Any>
) : OncePerRequestFilter() {
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        // extract the Bearer <access token> from header Authorization
        val authHeader = request.getHeader("Authorization")
        //  If there's no token (or it's not a Bearer token), let the request through
        // Spring Security will block it later if the endpoint requires auth.
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response)
            return
        }
        //extract jwt token only
        val accessToken = authHeader.substringAfter("Bearer ")

// If the token is on the desk, it means they logged out or were banned.
        val isBlacklisted = redisTemplate.hasKey("blacklist:$accessToken") == true
        if (isBlacklisted) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Token has been revoked.")
            return
        }

// VALIDATE & CACHE USER
        // --- 3. VALIDATE & CACHE USER ---
        if (jwtService.isValidToken(accessToken)) {
            val userId = jwtService.extractUserId(accessToken)

            if (SecurityContextHolder.getContext().authentication == null) {
                val cacheKey = "user:$userId"

                // A. Check the Redis Desk for the User
                var user = redisTemplate.opsForValue().get(cacheKey) as? User

                // B. Cache Miss! Go to PostgreSQL Basement
                if (user == null) {
                    user = userRepository.findByIdOrNull(userId)

                    if (user != null) {
                        // Save the user to the desk for 15 minutes!
                        redisTemplate.opsForValue().set(
                            cacheKey,
                            user,
                            Duration.ofMinutes(15)
                        )
                    }
                }

                // C. Log them in
                if (user != null) {
                    if (user.status == UserStatus.BANNED) {
                        response.sendError(HttpServletResponse.SC_FORBIDDEN, "This account is banned.")
                        return // Immediately halt the request!
                    }
                    //  Map the granular strings into Spring Authorities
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
        }
        filterChain.doFilter(request, response)
    }

}