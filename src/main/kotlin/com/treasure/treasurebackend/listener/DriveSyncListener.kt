package com.treasure.treasurebackend.listener

import com.treasure.treasurebackend.config.RabbitMqConfig
import com.treasure.treasurebackend.service.DriveSyncService
import kotlinx.coroutines.runBlocking
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.stereotype.Component

@Component
class DriveSyncListener(
    private val driveSyncService: DriveSyncService
) {

    @RabbitListener(queues = [RabbitMqConfig.MAIN_QUEUE])
    fun handleDriveSyncMessage(logId: Long) {
        // Bridge the synchronous AMQP listener into our coroutine world
        runBlocking {
            driveSyncService.processSingleSyncTask(logId)
        }
    }

    @RabbitListener(queues = [RabbitMqConfig.DLQ_QUEUE])
    fun handleDeadLetterMessage(logId: Long) {
        // If a message arrives here, it means it failed all 3 retry attempts.
        // We catch it in the graveyard and safely update PostgreSQL to FAILED.
        runBlocking {
            driveSyncService.markTaskAsFailed(logId)
        }
    }
}