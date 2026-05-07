package com.treasure.treasurebackend.config

import com.treasure.treasurebackend.client.ItadApiClient
import com.treasure.treasurebackend.client.interceptor.ItadAuthInterceptor
import com.treasure.treasurebackend.util.Constants
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.RestClient
import org.springframework.web.client.support.RestClientAdapter
import org.springframework.web.service.invoker.HttpServiceProxyFactory

@Configuration
class ItadConfig(
    private val itadAuthInterceptor: ItadAuthInterceptor
) {
    @Bean
    fun itadApiClient(): ItadApiClient {
        // 1. Build the client with the base URL and our Interceptor
        val restClient = RestClient.builder()
            .baseUrl(Constants.ITAD_URL)
            .requestInterceptor(itadAuthInterceptor)
            .build()

        // 2. Create the proxy factory (Spring's Retrofit engine)
        val adapter = RestClientAdapter.create(restClient)
        val factory = HttpServiceProxyFactory.builderFor(adapter).build()

        // 3. Generate the interface!
        return factory.createClient(ItadApiClient::class.java)
    }
}