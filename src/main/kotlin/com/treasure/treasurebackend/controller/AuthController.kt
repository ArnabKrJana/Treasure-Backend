package com.treasure.treasurebackend.controller

import com.treasure.treasurebackend.dto.*
import com.treasure.treasurebackend.service.AuthService
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val authService: AuthService
) {

    @PostMapping("/{provider}")
    fun login(
        @PathVariable provider: String,
        @Valid @RequestBody request: GoogleLoginRequest // Added @Valid
    ): ResponseEntity<AuthResponse> {
        if (provider.lowercase() != "google") {
            throw IllegalArgumentException("Unsupported provider: $provider")
        }

        val response = authService.loginWithGoogle(request.idToken)
        return ResponseEntity.ok(response)
    }

    @PostMapping("/refresh")
    fun refreshSession(
        @Valid @RequestBody request: RefreshTokenRequest // Added @Valid
    ): ResponseEntity<AuthResponse> {
        val response = authService.refreshSession(request.refreshToken)
        return ResponseEntity.ok(response)
    }

    @PostMapping("/logout")
    fun logout(
        @Valid @RequestBody request: RefreshTokenRequest // Added @Valid
    ): ResponseEntity<MessageResponse> {
        authService.logout(request.refreshToken)
        return ResponseEntity.ok(MessageResponse("Successfully logged out"))
    }

    @PostMapping("/google/drive-access")
    fun linkGoogleDrive(
        @Valid @RequestBody request: DriveAccessRequest // Added @Valid
    ): ResponseEntity<DriveAccessResponse> {
       // TODO("Not implemented yet,need google drive client secret to proceed,for now it is just mocked to avoid crash during testing endpoints.")
        return ResponseEntity.ok(
            DriveAccessResponse(
                message = "Google Drive successfully linked",
                driveLinked = true
            )
        )
    }

    // NOTE: The @ExceptionHandler has been completely deleted!
}