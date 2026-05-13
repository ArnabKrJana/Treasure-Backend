package com.treasure.treasurebackend.service.impl


import com.google.api.client.googleapis.auth.oauth2.GoogleRefreshTokenRequest
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.treasure.treasurebackend.client.GoogleDriveApiClient
import com.treasure.treasurebackend.dto.DriveSyncItemDto
import com.treasure.treasurebackend.dto.DriveSyncStatusResponse
import com.treasure.treasurebackend.entity.DriveSyncLog
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.SyncStatus
import com.treasure.treasurebackend.repository.DriveSyncLogRepository
import com.treasure.treasurebackend.service.DriveSyncService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient

@Service
class DriveSyncServiceImpl(
    private val driveSyncLogRepository: DriveSyncLogRepository,
    private val googleDriveClient: GoogleDriveApiClient,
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

            driveSyncLogRepository.saveAll(logsToSave)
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

    override suspend fun processPendingSyncQueue() = withContext(Dispatchers.IO) {
        val pendingTasks = driveSyncLogRepository.findTop15ByStatusOrderByCreatedAtAsc(SyncStatus.PENDING)

        if (pendingTasks.isEmpty()) return@withContext

        for (task in pendingTasks) {
            try {
                // 1. Fetch fresh Access Token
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

                // 2. Download Image (Using standard RestClient since URLs vary)
                val imageBytes = dynamicImageClient.get()
                    .uri(task.imageUrl)
                    .retrieve()
                    .body(ByteArray::class.java)
                    ?: throw Exception("Failed to download image from source URL.")

                // 3. Upload to Google Drive via API Interface
                val uploadResponse = googleDriveClient.uploadImage(
                    authHeader = "Bearer $activeAccessToken",
                    contentType = "image/jpeg",
                    imageBytes = imageBytes
                )

                if (uploadResponse.statusCode.is2xxSuccessful) {
                    task.status = SyncStatus.SUCCESS
                } else {
                    throw Exception("Google Drive API failed: ${uploadResponse.statusCode}")
                }

            } catch (e: Exception) {
                logger.error("Failed to sync image for GameID ${task.gameId}", e)
                task.status = SyncStatus.FAILED
                task.errorMessage = e.message?.take(250)
            }
        }

        // Save statuses
        driveSyncLogRepository.saveAll(pendingTasks)

        return@withContext
    }

}