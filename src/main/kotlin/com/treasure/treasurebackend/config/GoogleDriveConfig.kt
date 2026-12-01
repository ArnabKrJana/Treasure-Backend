package com.treasure.treasurebackend.config

import com.treasure.treasurebackend.client.GoogleDriveApiClient
import com.treasure.treasurebackend.util.Constants.GOOGLE_APIS_URL
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.RestClient
import org.springframework.web.client.support.RestClientAdapter
import org.springframework.web.service.invoker.HttpServiceProxyFactory

/**
 * Spring configuration providing HTTP infrastructure and declarative client beans
 * for interacting with Google Drive APIs.
 */
@Configuration
class GoogleDriveConfig(
    @Value("\${google.drive-base-url:$GOOGLE_APIS_URL}") private val googleApisUrl: String
) {

    /**
     * Provides a prototype-friendly [RestClient.Builder] instance for constructing customized HTTP clients.
     *
     * @return A new [RestClient.Builder] instance.
     */
    @Bean
    fun providesRestClientBuilder(): RestClient.Builder = RestClient.builder()

    /**
     * Instantiates the [GoogleDriveApiClient] HTTP interface proxy targeting Google APIs.
     *
     * @param restClientBuilder The [RestClient.Builder] bean used to assemble the client with [googleApisUrl].
     * @return Configured [GoogleDriveApiClient] interface proxy.
     */
    @Bean
    fun googleDriveApiClient(restClientBuilder: RestClient.Builder): GoogleDriveApiClient {
        val restClient = restClientBuilder
            .baseUrl(googleApisUrl)
            .build()

        val adapter = RestClientAdapter.create(restClient)
        val factory = HttpServiceProxyFactory.builderFor(adapter).build()

        return factory.createClient(GoogleDriveApiClient::class.java)
    }
}
