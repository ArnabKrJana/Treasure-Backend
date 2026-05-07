package com.treasure.treasurebackend.config

import com.treasure.treasurebackend.client.IgdbApiClient
import com.treasure.treasurebackend.client.TwitchAuthClient
import com.treasure.treasurebackend.client.interceptor.IgdbAuthInterceptor
import com.treasure.treasurebackend.util.Constants
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.RestClient
import org.springframework.web.client.support.RestClientAdapter
import org.springframework.web.service.invoker.HttpServiceProxyFactory

@Configuration
class IgdbConfig(
    private val igdbAuthInterceptor: IgdbAuthInterceptor
) {

    @Bean
    fun twitchAuthClient(): TwitchAuthClient {
        val restClient = RestClient.builder()
            .baseUrl(Constants.TWITCH_AUTH_URL)
            .build()
        val adapter = RestClientAdapter.create(restClient)
        return HttpServiceProxyFactory.builderFor(adapter).build().createClient(TwitchAuthClient::class.java)
    }

    @Bean
    fun igdbApiClient(): IgdbApiClient {
        val restClient = RestClient.builder()
            .baseUrl(Constants.IGDB_BASE_URL)
            .requestInterceptor(igdbAuthInterceptor) // Attach the dynamic header logic!
            .build()
        val adapter = RestClientAdapter.create(restClient)
        return HttpServiceProxyFactory.builderFor(adapter).build().createClient(IgdbApiClient::class.java)
    }
}