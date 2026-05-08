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
@RequestMapping("/api/auth")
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
        @Valid @RequestBody request: RefreshTokenRequest
    ): ResponseEntity<AuthResponse> {
        val response = authService.refreshSession(request.refreshToken)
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


    @PostMapping("/google/drive-access")
    fun linkGoogleDrive(
        @AuthenticationPrincipal user: User?,
        @Valid @RequestBody request: DriveAccessRequest
    ): ResponseEntity<DriveAccessResponse> {

        // Safety check: Our SecurityConfig should block unauthenticated users
        //Xtra precusion for authenticated user not to be null
        if (user == null) {
            throw IllegalStateException("You must be logged in to link Google Drive.")
        }

        // Pass the user and the one-time code to the Service
        val response = authService.linkGoogleDrive(user, request.serverAuthCode)

        return ResponseEntity.ok(response)
    }

}