package com.treasure.treasurebackend.config

import org.springframework.amqp.core.Binding
import org.springframework.amqp.core.BindingBuilder
import org.springframework.amqp.core.DirectExchange
import org.springframework.amqp.core.Queue
import org.springframework.amqp.core.QueueBuilder
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.jacksonObjectMapper

/**
 * RabbitMQ messaging configuration declaring queues, exchanges, bindings, and message serialization.
 *
 * Configures the messaging topology for Google Drive image synchronization, utilizing Raft-based
 * quorum queues for high availability and Dead Letter Exchanges (DLX) for failed task retention.
 */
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

    /**
     * Configures the JSON AMQP message converter using Jackson's Kotlin-aware object mapper.
     *
     * @return [JacksonJsonMessageConverter] configured for Kotlin JSON serialization.
     */
    @Bean
    fun jsonMessageConverter(): JacksonJsonMessageConverter {
        val jsonMapper = jacksonObjectMapper() as JsonMapper
        return JacksonJsonMessageConverter(jsonMapper)
    }

    /**
     * Declares the direct dead-letter exchange (DLX) for receiving permanently failed task messages.
     *
     * @return [DirectExchange] configured with [DLX_EXCHANGE].
     */
    @Bean
    fun deadLetterExchange(): DirectExchange = DirectExchange(DLX_EXCHANGE)

    /**
     * Declares the dead-letter queue (DLQ) utilizing durable quorum storage.
     *
     * @return Durable quorum [Queue] configured with [DLQ_QUEUE].
     */
    @Bean
    fun deadLetterQueue(): Queue = QueueBuilder.durable(DLQ_QUEUE).quorum().build()

    /**
     * Binds the dead-letter queue to the dead-letter exchange via [DLQ_ROUTING_KEY].
     *
     * @return The configured [Binding].
     */
    @Bean
    fun dlqBinding(): Binding = BindingBuilder.bind(deadLetterQueue()).to(deadLetterExchange()).with(DLQ_ROUTING_KEY)

    /**
     * Declares the primary direct exchange for dispatching media synchronization tasks.
     *
     * @return [DirectExchange] configured with [EXCHANGE_NAME].
     */
    @Bean
    fun mainExchange(): DirectExchange = DirectExchange(EXCHANGE_NAME)

    /**
     * Declares the primary task queue with durable quorum consensus and automated dead-letter routing.
     *
     * @return Durable quorum [Queue] configured with [MAIN_QUEUE] routing to [DLX_EXCHANGE].
     */
    @Bean
    fun mainQueue(): Queue {
        return QueueBuilder.durable(MAIN_QUEUE)
            .quorum()
            .deadLetterExchange(DLX_EXCHANGE)
            .deadLetterRoutingKey(DLQ_ROUTING_KEY)
            .build()
    }

    /**
     * Binds the primary sync queue to the primary exchange via [ROUTING_KEY].
     *
     * @return The configured [Binding].
     */
    @Bean
    fun mainBinding(): Binding = BindingBuilder.bind(mainQueue()).to(mainExchange()).with(ROUTING_KEY)
}
