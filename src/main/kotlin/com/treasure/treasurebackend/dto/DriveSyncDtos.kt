package com.treasure.treasurebackend.dto

import jakarta.validation.constraints.NotEmpty

/**
 * Request payload for dispatching a batch of game media assets to the Google Drive synchronization queue.
 *
 * @property items Non-empty list of [DriveSyncItemDto] entries defining game media to upload.
 */
data class DriveSyncRequest(
    @field:NotEmpty(message = "Items list cannot be empty")
    val items: List<DriveSyncItemDto>
)

/**
 * Descriptor representing a single game image targeted for cloud backup.
 *
 * @property gameId Unique identifier of the game to which the media belongs.
 * @property imageUrl Source CDN URL from which the image binary is downloaded.
 */
data class DriveSyncItemDto(
    val gameId: String,
    val imageUrl: String
)

/**
 * Status representation describing the progress or outcome of a Google Drive cloud backup task.
 *
 * @property gameId Identifier of the game associated with the sync task.
 * @property status Current execution status name (e.g., `"PENDING"`, `"SUCCESS"`, `"FAILED"`).
 * @property errorMessage Descriptive error explanation if synchronization encountered a failure, or null.
 */
data class DriveSyncStatusResponse(
    val gameId: String,
    val status: String,
    val errorMessage: String?
)
