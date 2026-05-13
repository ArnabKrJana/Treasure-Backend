package com.treasure.treasurebackend.job

import com.treasure.treasurebackend.service.DriveSyncService
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class DriveSyncJob(
    private val driveSyncService: DriveSyncService
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    // TIER 5: ASYNC DRIVE SYNC
    // Runs every 60 seconds
    @Scheduled(fixedDelay = 60000)
    fun executeTier5DriveSync() {
        runBlocking {
            try {
                driveSyncService.processPendingSyncQueue()
            } catch (e: Exception) {
                logger.error("TIER 5 SYNC FAILED: Error processing Drive Sync Queue", e)
            }
        }
    }
}