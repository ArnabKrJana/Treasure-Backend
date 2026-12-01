package com.treasure.treasurebackend.config

import com.treasure.treasurebackend.client.IgdbApiClient
import com.treasure.treasurebackend.client.TwitchAuthClient
import com.treasure.treasurebackend.client.interceptor.IgdbAuthInterceptor
import com.treasure.treasurebackend.util.Constants
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.RestClient
import org.springframework.web.client.support.RestClientAdapter
import org.springframework.web.service.invoker.HttpServiceProxyFactory

/**
 * Spring configuration providing HTTP service proxies for Twitch OAuth2 token services
 * and the IGDB video game database API.
 */
@Configuration
class IgdbConfig(
    @Value("\${twitch.auth-url:${Constants.TWITCH_AUTH_URL}}") private val twitchAuthUrl: String,
    @Value("\${igdb.base-url:${Constants.IGDB_BASE_URL}}") private val igdbBaseUrl: String
) {

    /**
     * Builds the declarative [TwitchAuthClient] HTTP service proxy for Twitch OAuth2 endpoints.
     *
     * @return Configured [TwitchAuthClient] client instance.
     */
    @Bean
    fun twitchAuthClient(): TwitchAuthClient {
        val restClient = RestClient.builder()
            .baseUrl(twitchAuthUrl)
            .build()
        val adapter = RestClientAdapter.create(restClient)
        return HttpServiceProxyFactory.builderFor(adapter).build().createClient(TwitchAuthClient::class.java)
    }

    /**
     * Builds the declarative [IgdbApiClient] HTTP service proxy for IGDB game catalog endpoints,
     * attaching [IgdbAuthInterceptor] for automated client ID and bearer token header injection.
     *
     * @param igdbAuthInterceptor Interceptor providing authentication headers.
     * @return Configured [IgdbApiClient] client instance.
     */
    @Bean
    fun igdbApiClient(igdbAuthInterceptor: IgdbAuthInterceptor): IgdbApiClient {
        val restClient = RestClient.builder()
            .baseUrl(igdbBaseUrl)
            .requestInterceptor(igdbAuthInterceptor)
            .build()
        val adapter = RestClientAdapter.create(restClient)
        return HttpServiceProxyFactory.builderFor(adapter).build().createClient(IgdbApiClient::class.java)
    }
}
