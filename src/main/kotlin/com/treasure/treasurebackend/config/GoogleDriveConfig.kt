package com.treasure.treasurebackend.config


import com.treasure.treasurebackend.client.GoogleDriveApiClient
import com.treasure.treasurebackend.util.Constants.GOOGLE_APIS_URL
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.RestClient
import org.springframework.web.client.support.RestClientAdapter
import org.springframework.web.service.invoker.HttpServiceProxyFactory

@Configuration
class GoogleDriveConfig {
    @Bean
    fun providesRestClientBuilder(): RestClient.Builder = RestClient.builder()

    @Bean
    fun googleDriveApiClient(restClientBuilder: RestClient.Builder): GoogleDriveApiClient {
        val restClient = restClientBuilder
            .baseUrl(GOOGLE_APIS_URL)
            .build()

        val adapter = RestClientAdapter.create(restClient)
        val factory = HttpServiceProxyFactory.builderFor(adapter).build()

        return factory.createClient(GoogleDriveApiClient::class.java)
    }
}