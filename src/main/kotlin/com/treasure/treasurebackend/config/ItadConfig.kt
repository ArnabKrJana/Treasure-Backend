package com.treasure.treasurebackend.config

import com.treasure.treasurebackend.client.ItadApiClient
import com.treasure.treasurebackend.client.interceptor.ItadAuthInterceptor
import com.treasure.treasurebackend.util.Constants
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.RestClient
import org.springframework.web.client.support.RestClientAdapter
import org.springframework.web.service.invoker.HttpServiceProxyFactory

/**
 * Spring configuration providing the HTTP service proxy for the IsThereAnyDeal (ITAD) API.
 *
 * @property itadAuthInterceptor Request interceptor injecting ITAD API keys and query parameter normalization.
 */
@Configuration
class ItadConfig(
    private val itadAuthInterceptor: ItadAuthInterceptor,
    @Value("\${itad.base-url:${Constants.ITAD_URL}}") private val baseUrl: String
) {

    /**
     * Builds and configures the [ItadApiClient] declarative HTTP interface proxy.
     *
     * @return Configured [ItadApiClient] client instance.
     */
    @Bean
    fun itadApiClient(): ItadApiClient {
        val restClient = RestClient.builder()
            .baseUrl(baseUrl)
            .requestInterceptor(itadAuthInterceptor)
            .build()

        val adapter = RestClientAdapter.create(restClient)
        val factory = HttpServiceProxyFactory.builderFor(adapter).build()

        return factory.createClient(ItadApiClient::class.java)
    }
}
