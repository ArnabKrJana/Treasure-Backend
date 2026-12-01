package com.treasure.treasurebackend.integration

import com.treasure.treasurebackend.config.RabbitMqConfig
import com.treasure.treasurebackend.entity.DriveSyncLog
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.SyncStatus
import com.treasure.treasurebackend.repository.DriveSyncLogRepository
import com.treasure.treasurebackend.repository.UserRepository
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.beans.factory.annotation.Autowired
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RabbitMqDlqIntegrationTest : BaseIntegrationTest() {

    @Autowired
    private lateinit var rabbitTemplate: RabbitTemplate

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var driveSyncLogRepository: DriveSyncLogRepository

    @BeforeEach
    fun cleanData() {
        driveSyncLogRepository.deleteAll()
        userRepository.deleteAll()
    }

    @Test
    fun `failed DriveSync message exhausts 3 RabbitMQ retries and routes to DLQ marking task FAILED`() {
        val user = userRepository.save(
            User(
                email = "dlq-tester@treasure.dev",
                providerId = "sub-dlq-1",
                driveLinked = false,
                googleRefreshToken = null
            )
        )
        val savedLog = driveSyncLogRepository.save(
            DriveSyncLog(
                user = user,
                gameId = "g-dlq-1",
                imageUrl = "https://cdn.example/cover.jpg",
                status = SyncStatus.PENDING
            )
        )

        rabbitTemplate.convertAndSend(
            RabbitMqConfig.EXCHANGE_NAME,
            RabbitMqConfig.ROUTING_KEY,
            savedLog.id
        )

        await().atMost(Duration.ofSeconds(15)).untilAsserted {
            val updated = driveSyncLogRepository.findById(savedLog.id).orElseThrow()
            assertEquals(SyncStatus.FAILED, updated.status)
            assertNotNull(updated.errorMessage)
            assertTrue(updated.errorMessage!!.contains("missing"))
        }
    }
}
