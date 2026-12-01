package com.treasure.treasurebackend.config

import com.treasure.treasurebackend.client.SteamApiClient
import com.treasure.treasurebackend.util.Constants
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.RestClient
import org.springframework.web.client.support.RestClientAdapter
import org.springframework.web.service.invoker.HttpServiceProxyFactory

/**
 * Spring configuration providing the declarative HTTP service proxy for the Steam Storefront Web API.
 */
@Configuration
class SteamConfig(
    @Value("\${steam.base-url:${Constants.STEAM_URL}}") private val baseUrl: String
) {

    /**
     * Builds and configures the [SteamApiClient] declarative HTTP interface proxy.
     *
     * Sets the base URL to [baseUrl] (defaulting to [Constants.STEAM_URL]).
     *
     * @return Configured [SteamApiClient] client instance.
     */
    @Bean
    fun steamApiClient(): SteamApiClient {
        val restClient = RestClient.builder()
            .baseUrl(baseUrl)
            .build()

        val adapter = RestClientAdapter.create(restClient)
        val factory = HttpServiceProxyFactory.builderFor(adapter).build()

        return factory.createClient(SteamApiClient::class.java)
    }
}
