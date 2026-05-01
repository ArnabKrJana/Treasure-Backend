package com.treasure.treasurebackend.dto

import com.treasure.treasurebackend.entity.enums.Role
import jakarta.validation.constraints.NotBlank

// --- REQUESTS ---

data class GoogleLoginRequest(
    @field:NotBlank(message = "idToken cannot be empty")
    val idToken: String
)

data class RefreshTokenRequest(
    @field:NotBlank(message = "refreshToken cannot be empty")
    val refreshToken: String
)

data class DriveAccessRequest(
    @field:NotBlank(message = "serverAuthCode cannot be empty")
    val serverAuthCode: String
)

// --- RESPONSES ---

data class AuthResponse(
    val accessToken: String,
    val refreshToken: String,
    val user: UserDto
)

data class MessageResponse(
    val message: String
)

data class DriveAccessResponse(
    val message: String,
    val driveLinked: Boolean
)

data class UserDto(
    val id: Long,
    val email: String,
    val fullName: String?,
    val profilePicture: String?,
    val role: Role
)