package com.treasure.treasurebackend.security

import com.treasure.treasurebackend.entity.enums.Role
import com.treasure.treasurebackend.repository.UserRepository
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.data.repository.findByIdOrNull
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
class JwtAuthenticationFilter(
    private val jwtService: JwtService,
    private val userRepository: UserRepository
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
// validate token
        if (jwtService.isValidToken(accessToken)) {
            val userId = jwtService.extractUserId(accessToken)
            //If Spring doesn't already have an active login for this request i.e. user is
            if (SecurityContextHolder.getContext().authentication == null) {
                val user = userRepository.findByIdOrNull(userId)
                if (user != null) {
                    // Tell Spring what roles this user has (e.g., ROLE_USER, ROLE_ADMIN)
                    val authorities = listOf(SimpleGrantedAuthority("ROLE_${user.role.name}"))
                    val authToken = UsernamePasswordAuthenticationToken(
                        user, // We save our custom User object so we can use it in Controllers!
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