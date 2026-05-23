package com.treasure.treasurebackend.config


import org.springframework.amqp.core.*
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.jacksonObjectMapper
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class RabbitMqConfig {

    companion object {
        const val EXCHANGE_NAME = "drive.sync.exchange"
        const val MAIN_QUEUE = "drive.sync.queue"
        const val ROUTING_KEY = "drive.sync.routingKey"

        const val DLX_EXCHANGE = "drive.sync.dlx"
        const val DLQ_QUEUE = "drive.sync.dlq"
        const val DLQ_ROUTING_KEY = "drive.sync.dlqRoutingKey"
    }

    // Tells Spring to serialize messages to JSON instead of bulky Java Bytes
    @Bean
    fun jsonMessageConverter(): JacksonJsonMessageConverter {
        // jacksonObjectMapper() automatically registers the Kotlin module.
        val jsonMapper = jacksonObjectMapper() as JsonMapper
        return JacksonJsonMessageConverter(jsonMapper)
    }

    // --- 1. Dead Letter Infrastructure (The Graveyard) ---
    @Bean
    fun deadLetterExchange(): DirectExchange = DirectExchange(DLX_EXCHANGE)

    @Bean
    fun deadLetterQueue(): Queue = QueueBuilder.durable(DLQ_QUEUE).quorum().build()

    @Bean
    fun dlqBinding(): Binding = BindingBuilder.bind(deadLetterQueue()).to(deadLetterExchange()).with(DLQ_ROUTING_KEY)

    // --- 2. Main Infrastructure ---
    @Bean
    fun mainExchange(): DirectExchange = DirectExchange(EXCHANGE_NAME)

    @Bean
    fun mainQueue(): Queue {
        return QueueBuilder.durable(MAIN_QUEUE)
            .quorum() // High Availability Raft Consensus
            .deadLetterExchange(DLX_EXCHANGE) // Tell RabbitMQ where to send failed messages
            .deadLetterRoutingKey(DLQ_ROUTING_KEY)
            .build()
    }

    @Bean
    fun mainBinding(): Binding = BindingBuilder.bind(mainQueue()).to(mainExchange()).with(ROUTING_KEY)
}