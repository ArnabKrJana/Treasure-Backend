

package com.treasure.treasurebackend.service

import com.treasure.treasurebackend.dto.DriveSyncItemDto
import com.treasure.treasurebackend.dto.DriveSyncStatusResponse
import com.treasure.treasurebackend.entity.User

interface DriveSyncService {
    suspend fun queueImagesForSync(user: User, items: List<DriveSyncItemDto>): String
    suspend fun checkSyncStatus(userId: Long, gameIds: List<String>): List<DriveSyncStatusResponse>

    suspend fun processSingleSyncTask(logId: Long)
    suspend fun markTaskAsFailed(logId: Long)
}