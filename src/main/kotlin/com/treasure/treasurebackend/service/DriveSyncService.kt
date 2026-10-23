package com.treasure.treasurebackend.service

import com.treasure.treasurebackend.dto.DriveSyncItemDto
import com.treasure.treasurebackend.dto.DriveSyncStatusResponse
import com.treasure.treasurebackend.entity.User

/**
 * Service contract orchestrating user game image backups and cloud synchronization
 * with Google Drive using asynchronous RabbitMQ message queues.
 */
interface DriveSyncService {

    /**
     * Enqueues a batch of game artwork images for cloud synchronization.
     *
     * Creates persistent sync log records and dispatches messages to RabbitMQ for asynchronous upload.
     *
     * @param user The authenticated [User] whose Drive will receive the images.
     * @param items List of [DriveSyncItemDto] entries containing game IDs and image URLs to upload.
     * @return Confirmation message indicating how many images were enqueued.
     * @throws IllegalStateException If the user has not linked their Google Drive account.
     */
    suspend fun queueImagesForSync(user: User, items: List<DriveSyncItemDto>): String

    /**
     * Retrieves the current synchronization status for a collection of game IDs belonging to a user.
     *
     * @param userId The unique database ID of the user.
     * @param gameIds List of game identifiers to query.
     * @return List of [DriveSyncStatusResponse] objects detailing progress and any error descriptions.
     */
    suspend fun checkSyncStatus(userId: Long, gameIds: List<String>): List<DriveSyncStatusResponse>

    /**
     * Processes an individual sync task: downloads the image binary from CDN, exchanges the user's
     * stored Google Refresh Token for an active access token, and uploads the media to Google Drive API.
     *
     * @param logId The database identifier of the [com.treasure.treasurebackend.entity.DriveSyncLog] to process.
     */
    suspend fun processSingleSyncTask(logId: Long)

    /**
     * Marks a sync log record as permanently failed in the database.
     *
     * @param logId The database identifier of the sync task.
     */
    suspend fun markTaskAsFailed(logId: Long)
}
