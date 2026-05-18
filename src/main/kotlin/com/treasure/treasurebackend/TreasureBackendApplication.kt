package com.treasure.treasurebackend

import java.util.TimeZone.*
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration
import org.springframework.data.web.config.EnableSpringDataWebSupport
import org.springframework.retry.annotation.EnableRetry
import org.springframework.scheduling.annotation.EnableScheduling


@SpringBootApplication(exclude = [UserDetailsServiceAutoConfiguration::class])
@EnableSpringDataWebSupport(pageSerializationMode = EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO)
@EnableScheduling
@EnableRetry
class TreasureBackendApplication

fun main(args: Array<String>) {
    setDefault(getTimeZone("Asia/Kolkata"))
    runApplication<TreasureBackendApplication>(*args)
}
