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

@Service
class DriveSyncServiceImpl(
    private val driveSyncLogRepository: DriveSyncLogRepository,
    private val googleDriveClient: GoogleDriveApiClient,
    private val userRepository: UserRepository,
    private val rabbitTemplate: RabbitTemplate, // INJECTED
    restClientBuilder: RestClient.Builder,
    @Value("\${google.client-id}") private val googleClientId: String,
    @Value("\${google.client-secret}") private val googleClientSecret: String
) : DriveSyncService {
    private val logger = LoggerFactory.getLogger(javaClass)
    private val dynamicImageClient = restClientBuilder.build()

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

            // THE PRODUCER: Instantly publish the DB IDs to the Exchange
            savedLogs.forEach { log ->
                rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE_NAME, RabbitMqConfig.ROUTING_KEY, log.id)
            }

            return@withContext "Successfully queued ${items.size} images for Google Drive upload."
        }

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

                // 1. Wipe the dead token & unlink the drive
                task.user.googleRefreshToken = null
                task.user.driveLinked = false
                userRepository.save(task.user)

                // 2. Mark the task as permanently FAILED with our specific flag
                task.status = SyncStatus.FAILED
                task.errorMessage = "AUTH_REVOKED"
                driveSyncLogRepository.save(task)

                // NOTE: We DO NOT throw 'e' here. We want RabbitMQ to drop this message completely.
            } else {
                // Other Google API auth errors (e.g., temporary Google outage)
                logger.error("Google API Error for GameID ${task.gameId}. Triggering Retry.", e)
                task.errorMessage = e.message?.take(250)
                driveSyncLogRepository.save(task)
                throw e // Throw so RabbitMQ retries 2s -> 4s -> DLQ
            }
        } catch (e: Exception) {
            // Standard network or processing failure
            logger.error("Failed to sync image for GameID ${task.gameId}. Triggering Retry/DLQ.", e)
            task.errorMessage = e.message?.take(250)
            driveSyncLogRepository.save(task)
            throw e // Throw so RabbitMQ retries 2s -> 4s -> DLQ
        }
        //        catch (e: Exception) {
//            // CRITICAL: We MUST throw the exception here!
//            // If we swallow it, RabbitMQ assumes success and deletes the message.
//            // By throwing it, Spring AMQP catches it and triggers the 2s -> 4s Backoff logic.
//            logger.error("Failed to sync image for GameID ${task.gameId}. Triggering Retry/DLQ.", e)
//            task.errorMessage = e.message?.take(250)
//            driveSyncLogRepository.save(task)
//            throw e
//        }
    }

    override suspend fun markTaskAsFailed(logId: Long) = withContext(Dispatchers.IO) {
        val task = driveSyncLogRepository.findById(logId).orElse(null) ?: return@withContext
        task.status = SyncStatus.FAILED
        driveSyncLogRepository.save(task)
    }
}