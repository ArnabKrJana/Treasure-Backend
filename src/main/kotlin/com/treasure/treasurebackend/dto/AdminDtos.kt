package com.treasure.treasurebackend.dto

import jakarta.validation.constraints.NotBlank

/**
 * Request payload for administrative modification of a user's operational status.
 *
 * @property status The new target status string (e.g., "ACTIVE" or "BANNED").
 * @property reason Optional administrative justification or context for the status update.
 */
data class UserStatusUpdateRequest(
    @field:NotBlank(message = "Status cannot be empty")
    val status: String,
    val reason: String? = null
)
