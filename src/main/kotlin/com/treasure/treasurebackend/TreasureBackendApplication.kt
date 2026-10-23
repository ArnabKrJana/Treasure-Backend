package com.treasure.treasurebackend

import java.util.TimeZone.*
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration
import org.springframework.data.web.config.EnableSpringDataWebSupport
import org.springframework.retry.annotation.EnableRetry
import org.springframework.scheduling.annotation.EnableScheduling

/**
 * Main Spring Boot application entry point and configuration bootstrap for Treasure Backend.
 *
 * Configures foundational Spring context behaviors:
 * - Excludes [UserDetailsServiceAutoConfiguration] to disable default Spring Security in-memory user generation.
 * - Enables [EnableSpringDataWebSupport] with [EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO] for consistent REST page serialization.
 * - Enables [EnableScheduling] to drive background deal synchronization and database pruning jobs.
 * - Enables [EnableRetry] to support declarative retry policies across external HTTP integrations.
 */
@SpringBootApplication(exclude = [UserDetailsServiceAutoConfiguration::class])
@EnableSpringDataWebSupport(pageSerializationMode = EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO)
@EnableScheduling
@EnableRetry
class TreasureBackendApplication

/**
 * Application runtime entry point.
 *
 * Sets the JVM default timezone to `"Asia/Kolkata"` to guarantee consistent timestamp
 * evaluation across database interactions and scheduled cron jobs, then initializes the
 * Spring application context.
 *
 * @param args Command-line arguments passed to the application.
 */
fun main(args: Array<String>) {
    setDefault(getTimeZone("Asia/Kolkata"))
    runApplication<TreasureBackendApplication>(*args)
}
