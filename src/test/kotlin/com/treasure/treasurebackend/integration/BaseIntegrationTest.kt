package com.treasure.treasurebackend.integration

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import com.treasure.treasurebackend.job.GameSyncJob
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.testcontainers.containers.GenericContainer
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.rabbitmq.RabbitMQContainer
import org.testcontainers.utility.DockerImageName

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class BaseIntegrationTest {

    // Prevent startup @Scheduled Tier-1 sync from firing live HTTP requests during tests
    @MockitoBean
    protected lateinit var gameSyncJob: GameSyncJob

    companion object {
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:16-alpine").apply {
            start()
        }

        val redis: GenericContainer<*> = GenericContainer(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379)
            .apply { start() }

        val rabbitMq: RabbitMQContainer = RabbitMQContainer("rabbitmq:4.0-alpine").apply {
            start()
        }

        val wireMock: WireMockServer = WireMockServer(wireMockConfig().dynamicPort()).apply {
            start()
        }

        @JvmStatic
        @DynamicPropertySource
        fun registerInfrastructureProperties(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { postgres.jdbcUrl }
            registry.add("spring.datasource.username") { postgres.username }
            registry.add("spring.datasource.password") { postgres.password }
            registry.add("spring.datasource.driver-class-name") { "org.postgresql.Driver" }

            registry.add("spring.flyway.url") { postgres.jdbcUrl }
            registry.add("spring.flyway.user") { postgres.username }
            registry.add("spring.flyway.password") { postgres.password }

            registry.add("spring.data.redis.host") { redis.host }
            registry.add("spring.data.redis.port") { redis.getMappedPort(6379) }

            registry.add("spring.rabbitmq.host") { rabbitMq.host }
            registry.add("spring.rabbitmq.port") { rabbitMq.amqpPort }
            registry.add("spring.rabbitmq.username") { rabbitMq.adminUsername }
            registry.add("spring.rabbitmq.password") { rabbitMq.adminPassword }

            registry.add("itad.base-url") { wireMock.baseUrl() }
            registry.add("steam.base-url") { wireMock.baseUrl() }
            registry.add("twitch.auth-url") { wireMock.baseUrl() }
            registry.add("igdb.base-url") { wireMock.baseUrl() }
            registry.add("google.drive-base-url") { wireMock.baseUrl() }
        }
    }
}
