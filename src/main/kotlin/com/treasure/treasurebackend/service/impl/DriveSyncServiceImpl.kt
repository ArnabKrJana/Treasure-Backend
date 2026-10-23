package com.treasure.treasurebackend.service.impl

import com.google.api.client.auth.oauth2.TokenResponseException
import com.google.api.client.googleapis.auth.oauth2.GoogleRefreshTokenRequest
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.treasure.treasurebackend.client.GoogleDriveApiClient
import com.treasure.treasurebackend.config.RabbitMqConfig
import com.treasure.treasurebackend.dto.DriveSyncItemDto
import com.treasure.treasurebackend.dto.DriveSyncStatusResponse
import com.treasure.treasurebackend.entity.DriveSyncLog
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.SyncStatus
import com.treasure.treasurebackend.repository.DriveSyncLogRepository
import com.treasure.treasurebackend.repository.UserRepository
import com.treasure.treasurebackend.service.DriveSyncService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient

/**
 * Concrete implementation of [DriveSyncService] managing asynchronous background synchronization
 * of game artwork to user Google Drive storage via RabbitMQ task queues.
 *
 * @property driveSyncLogRepository Repository for persisting and tracking sync task status.
 * @property googleDriveClient REST client interface for interacting with the Google Drive API.
 * @property userRepository Repository for updating user account drive credentials upon revocation.
 * @property rabbitTemplate AMQP template for publishing sync task messages to RabbitMQ exchange.
 * @param restClientBuilder Builder for constructing the internal dynamic image downloader client.
 * @property googleClientId Client ID for Google OAuth token refresh operations.
 * @property googleClientSecret Client secret for Google OAuth token refresh operations.
 */
@Service
class DriveSyncServiceImpl(
    private val driveSyncLogRepository: DriveSyncLogRepository,
    private val googleDriveClient: GoogleDriveApiClient,
    private val userRepository: UserRepository,
    private val rabbitTemplate: RabbitTemplate,
    restClientBuilder: RestClient.Builder,
    @Value("\${google.client-id}") private val googleClientId: String,
    @Value("\${google.client-secret}") private val googleClientSecret: String
) : DriveSyncService {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val dynamicImageClient = restClientBuilder.build()

    /**
     * Enqueues an array of game image items for background synchronization.
     *
     * Validates that Google Drive is linked for the user, persists [DriveSyncLog] records
     * in the database, and immediately dispatches task IDs to the configured RabbitMQ exchange.
     *
     * @param user The authenticated [User] owning the target Google Drive.
     * @param items Collection of [DriveSyncItemDto] entries containing game ID and image URL.
     * @return Confirmation message stating the number of queued images.
     * @throws IllegalStateException If the user does not have a linked Google Drive account.
     */
    override suspend fun queueImagesForSync(user: User, items: List<DriveSyncItemDto>): String =
        withContext(Dispatchers.IO) {
            if (!user.driveLinked || user.googleRefreshToken == null) {
                throw IllegalStateException("Google Drive is not linked to this account.")
            }

            val logsToSave = items.map { item ->
                DriveSyncLog(
                    user = user,
                    gameId = item.gameId,
                    imageUrl = item.imageUrl
                )
            }

            val savedLogs = driveSyncLogRepository.saveAll(logsToSave)

            savedLogs.forEach { log ->
                rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE_NAME, RabbitMqConfig.ROUTING_KEY, log.id)
            }

            return@withContext "Successfully queued ${items.size} images for Google Drive upload."
        }

    /**
     * Queries the persistence repository for sync logs corresponding to specified game IDs for a user.
     *
     * @param userId Database identifier of the user.
     * @param gameIds List of game ID strings to inspect.
     * @return List of [DriveSyncStatusResponse] objects with current execution status.
     */
    override suspend fun checkSyncStatus(userId: Long, gameIds: List<String>): List<DriveSyncStatusResponse> =
        withContext(Dispatchers.IO) {
            val logs = driveSyncLogRepository.findByUserIdAndGameIdIn(userId, gameIds)
            return@withContext logs.map { log ->
                DriveSyncStatusResponse(
                    gameId = log.gameId,
                    status = log.status.name,
                    errorMessage = log.errorMessage
                )
            }
        }

    /**
     * Processes an individual sync task by ID.
     *
     * Fetches the task record, exchanges the stored Google Refresh Token for an active access token,
     * downloads the remote image bytes, and uploads the media to Google Drive.
     *
     * Catches and handles OAuth token revocation (`invalid_grant`) by unlinking the user's Drive account,
     * or rethrows transient exceptions so RabbitMQ executes backoff and retry policies.
     *
     * @param logId Database identifier of the sync task record.
     */
    override suspend fun processSingleSyncTask(logId: Long) = withContext(Dispatchers.IO) {
        val task = driveSyncLogRepository.findWithUserById(logId) ?: return@withContext
        if (task.status != SyncStatus.PENDING) return@withContext

        try {
            val refreshToken = task.user.googleRefreshToken
                ?: throw Exception("User revoked Drive access or token is missing.")

            val tokenResponse = GoogleRefreshTokenRequest(
                NetHttpTransport(),
                GsonFactory.getDefaultInstance(),
                refreshToken,
                googleClientId,
                googleClientSecret
            ).execute()

            val activeAccessToken = tokenResponse.accessToken

            val imageBytes = dynamicImageClient.get()
                .uri(task.imageUrl)
                .retrieve()
                .body(ByteArray::class.java)
                ?: throw Exception("Failed to download image from source URL.")

            val uploadResponse = googleDriveClient.uploadImage(
                authHeader = "Bearer $activeAccessToken",
                contentType = "image/jpeg",
                imageBytes = imageBytes
            )

            if (uploadResponse.statusCode.is2xxSuccessful) {
                task.status = SyncStatus.SUCCESS
                driveSyncLogRepository.save(task)
            } else {
                throw Exception("Google Drive API failed: ${uploadResponse.statusCode}")
            }

        } catch (e: TokenResponseException) {
            if (e.details?.error == "invalid_grant") {
                logger.error("Google Drive token revoked for User ${task.user.id}. Wiping token.")

                task.user.googleRefreshToken = null
                task.user.driveLinked = false
                userRepository.save(task.user)

                task.status = SyncStatus.FAILED
                task.errorMessage = "AUTH_REVOKED"
                driveSyncLogRepository.save(task)
            } else {
                logger.error("Google API Error for GameID ${task.gameId}. Triggering Retry.", e)
                task.errorMessage = e.message?.take(250)
                driveSyncLogRepository.save(task)
                throw e
            }
        } catch (e: Exception) {
            logger.error("Failed to sync image for GameID ${task.gameId}. Triggering Retry/DLQ.", e)
            task.errorMessage = e.message?.take(250)
            driveSyncLogRepository.save(task)
            throw e
        }
    }

    /**
     * Marks a sync log task as permanently failed in the database.
     *
     * @param logId Database identifier of the sync task record.
     */
    override suspend fun markTaskAsFailed(logId: Long) = withContext(Dispatchers.IO) {
        val task = driveSyncLogRepository.findById(logId).orElse(null) ?: return@withContext
        task.status = SyncStatus.FAILED
        driveSyncLogRepository.save(task)
    }
}
