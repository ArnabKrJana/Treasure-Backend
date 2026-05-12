package com.treasure.treasurebackend.dto

import jakarta.validation.constraints.NotBlank

data class UserStatusUpdateRequest(
    @field:NotBlank(message = "Status cannot be empty")
    val status: String, // "ACTIVE" or "BANNED"
    val reason: String? = null
)