package com.treasure.treasurebackend.controller

import com.treasure.treasurebackend.dto.*
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.service.AuthService
import com.treasure.treasurebackend.service.impl.AuthServiceImpl
import com.treasure.treasurebackend.util.extractAccessToken
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/auth")
class AuthController(
    private val authService: AuthService
) {

    @PostMapping("/{provider}")
    fun login(
        @PathVariable provider: String,
        @Valid @RequestBody request: GoogleLoginRequest
    ): ResponseEntity<AuthResponse> {
        if (provider.lowercase() != "google") {
            throw IllegalArgumentException("Unsupported provider: $provider")
        }

        val response = authService.loginWithGoogle(request.idToken)
        return ResponseEntity.ok(response)
    }

    @PostMapping("/refresh")
    fun refreshSession(
        @Valid @RequestBody request: RefreshTokenRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<AuthResponse> {
        // Extract the old access token from the Authorization header
        val oldAccessToken = httpRequest.extractAccessToken()
        val response = authService.refreshSession(request.refreshToken, oldAccessToken)
        return ResponseEntity.ok(response)
    }

    @PostMapping("/logout")
    fun logout(
        @Valid @RequestBody request: RefreshTokenRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<MessageResponse> {
        val accessToken = httpRequest.extractAccessToken()
        authService.logout(request.refreshToken, accessToken)

        return ResponseEntity.ok(MessageResponse("Successfully logged out"))
    }




}