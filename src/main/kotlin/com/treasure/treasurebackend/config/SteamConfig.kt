package com.treasure.treasurebackend.config


import com.treasure.treasurebackend.client.SteamApiClient
import com.treasure.treasurebackend.util.Constants
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.RestClient
import org.springframework.web.client.support.RestClientAdapter
import org.springframework.web.service.invoker.HttpServiceProxyFactory

@Configuration
class SteamConfig {

    @Bean
    fun steamApiClient(): SteamApiClient {
        val restClient = RestClient.builder()
            // Pulls "https://store.steampowered.com/api" from your existing Constants.kt
            .baseUrl(Constants.STEAM_URL)
            .build()

        val adapter = RestClientAdapter.create(restClient)
        val factory = HttpServiceProxyFactory.builderFor(adapter).build()

        return factory.createClient(SteamApiClient::class.java)
    }
}