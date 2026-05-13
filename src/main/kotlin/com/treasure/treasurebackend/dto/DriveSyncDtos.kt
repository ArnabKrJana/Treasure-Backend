package com.treasure.treasurebackend.dto


import jakarta.validation.constraints.NotEmpty

data class DriveSyncRequest(
    @field:NotEmpty(message = "Items list cannot be empty")
    val items: List<DriveSyncItemDto>
)

data class DriveSyncItemDto(
    val gameId: String,
    val imageUrl: String
)

data class DriveSyncStatusResponse(
    val gameId: String,
    val status: String,
    val errorMessage: String?
)