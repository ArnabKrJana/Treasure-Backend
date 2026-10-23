package com.treasure.treasurebackend.listener

import com.treasure.treasurebackend.config.RabbitMqConfig
import com.treasure.treasurebackend.service.DriveSyncService
import kotlinx.coroutines.runBlocking
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.stereotype.Component

/**
 * RabbitMQ message listener component for processing Google Drive asset synchronization tasks.
 *
 * Consumes messages from the primary synchronization queue to transfer game box-art and media
 * to user Google Drive directories asynchronously. Also monitors the Dead Letter Queue (DLQ)
 * to intercept tasks that have exhausted all retry attempts and update their state to [com.treasure.treasurebackend.entity.enums.SyncStatus.FAILED].
 *
 * @property driveSyncService Application service responsible for executing Google Drive upload operations.
 */
@Component
class DriveSyncListener(
    private val driveSyncService: DriveSyncService
) {

    /**
     * Consumes task messages from the primary RabbitMQ synchronization queue.
     *
     * Bridges Spring AMQP's synchronous container thread into a Kotlin coroutine context
     * using [runBlocking] to execute the suspending Drive upload workflow.
     *
     * @param logId The primary key identifier of the [com.treasure.treasurebackend.entity.DriveSyncLog] to process.
     */
    @RabbitListener(queues = [RabbitMqConfig.MAIN_QUEUE])
    fun handleDriveSyncMessage(logId: Long) {
        runBlocking {
            driveSyncService.processSingleSyncTask(logId)
        }
    }

    /**
     * Consumes exhausted messages from the RabbitMQ Dead Letter Queue (DLQ).
     *
     * Invoked when a task message has failed all configured retry attempts. Marks the
     * corresponding database log entity as terminal failure to prevent orphaned pending states.
     *
     * @param logId The primary key identifier of the failed [com.treasure.treasurebackend.entity.DriveSyncLog].
     */
    @RabbitListener(queues = [RabbitMqConfig.DLQ_QUEUE])
    fun handleDeadLetterMessage(logId: Long) {
        runBlocking {
            driveSyncService.markTaskAsFailed(logId)
        }
    }
}
