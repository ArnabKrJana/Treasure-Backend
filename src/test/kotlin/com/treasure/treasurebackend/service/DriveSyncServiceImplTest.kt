package com.treasure.treasurebackend.service

import com.treasure.treasurebackend.client.GoogleDriveApiClient
import com.treasure.treasurebackend.config.RabbitMqConfig
import com.treasure.treasurebackend.dto.DriveSyncItemDto
import com.treasure.treasurebackend.entity.DriveSyncLog
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.SyncStatus
import com.treasure.treasurebackend.repository.DriveSyncLogRepository
import com.treasure.treasurebackend.repository.UserRepository
import com.treasure.treasurebackend.service.impl.DriveSyncServiceImpl
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.web.client.RestClient
import java.util.Optional
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DriveSyncServiceImplTest {

    private val driveSyncLogRepository: DriveSyncLogRepository = mockk()
    private val googleDriveClient: GoogleDriveApiClient = mockk()
    private val userRepository: UserRepository = mockk()
    private val rabbitTemplate: RabbitTemplate = mockk()
    private val restClientBuilder: RestClient.Builder = mockk(relaxed = true)

    private lateinit var service: DriveSyncServiceImpl

    @BeforeEach
    fun setUp() {
        service = DriveSyncServiceImpl(
            driveSyncLogRepository = driveSyncLogRepository,
            googleDriveClient = googleDriveClient,
            userRepository = userRepository,
            rabbitTemplate = rabbitTemplate,
            restClientBuilder = restClientBuilder,
            googleClientId = "client-id",
            googleClientSecret = "client-secret"
        )
    }

    @Test
    fun `queueImagesForSync throws IllegalStateException when Google Drive is not linked`() = runTest {
        val unlinkedUser = User(id = 1L, email = "u@test.dev", driveLinked = false, googleRefreshToken = null)

        assertFailsWith<IllegalStateException> {
            service.queueImagesForSync(unlinkedUser, listOf(DriveSyncItemDto("g1", "https://img/1.jpg")))
        }

        verify(exactly = 0) { driveSyncLogRepository.saveAll(any<List<DriveSyncLog>>()) }
        verify(exactly = 0) { rabbitTemplate.convertAndSend(any<String>(), any<String>(), any<Any>()) }
    }

    @Test
    fun `queueImagesForSync persists sync logs and publishes each log ID to RabbitMQ`() = runTest {
        val linkedUser = User(id = 1L, email = "u@test.dev", driveLinked = true, googleRefreshToken = "refresh-xyz")
        val items = listOf(
            DriveSyncItemDto("g1", "https://img/1.jpg"),
            DriveSyncItemDto("g2", "https://img/2.jpg")
        )
        val persisted = listOf(
            DriveSyncLog(id = 101L, user = linkedUser, gameId = "g1", imageUrl = "https://img/1.jpg"),
            DriveSyncLog(id = 102L, user = linkedUser, gameId = "g2", imageUrl = "https://img/2.jpg")
        )

        every { driveSyncLogRepository.saveAll(any<List<DriveSyncLog>>()) } returns persisted
        every { rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE_NAME, RabbitMqConfig.ROUTING_KEY, any<Long>()) } just runs

        val message = service.queueImagesForSync(linkedUser, items)

        assertEquals("Successfully queued 2 images for Google Drive upload.", message)
        verify(exactly = 1) {
            rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE_NAME, RabbitMqConfig.ROUTING_KEY, 101L)
        }
        verify(exactly = 1) {
            rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE_NAME, RabbitMqConfig.ROUTING_KEY, 102L)
        }
    }

    @Test
    fun `checkSyncStatus maps DriveSyncLog entities to DriveSyncStatusResponse DTOs`() = runTest {
        val user = User(id = 1L, email = "u@test.dev")
        val logs = listOf(
            DriveSyncLog(id = 1L, user = user, gameId = "g1", imageUrl = "u1", status = SyncStatus.SUCCESS),
            DriveSyncLog(
                id = 2L,
                user = user,
                gameId = "g2",
                imageUrl = "u2",
                status = SyncStatus.FAILED,
                errorMessage = "AUTH_REVOKED"
            )
        )
        every { driveSyncLogRepository.findByUserIdAndGameIdIn(1L, listOf("g1", "g2")) } returns logs

        val statuses = service.checkSyncStatus(1L, listOf("g1", "g2"))

        assertEquals(2, statuses.size)
        assertEquals("SUCCESS", statuses[0].status)
        assertEquals("FAILED", statuses[1].status)
        assertEquals("AUTH_REVOKED", statuses[1].errorMessage)
    }

    @Test
    fun `markTaskAsFailed transitions existing log to FAILED`() = runTest {
        val user = User(id = 1L, email = "u@test.dev")
        val log = DriveSyncLog(id = 55L, user = user, gameId = "g1", imageUrl = "u1", status = SyncStatus.PENDING)
        every { driveSyncLogRepository.findById(55L) } returns Optional.of(log)
        every { driveSyncLogRepository.save(log) } returns log

        service.markTaskAsFailed(55L)

        assertEquals(SyncStatus.FAILED, log.status)
        verify(exactly = 1) { driveSyncLogRepository.save(log) }
    }
}
