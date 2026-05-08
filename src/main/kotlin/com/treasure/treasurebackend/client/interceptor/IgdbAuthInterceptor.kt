package com.treasure.treasurebackend.client.interceptor

import com.treasure.treasurebackend.service.TwitchTokenService
import com.treasure.treasurebackend.service.impl.TwitchTokenServiceImpl
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpRequest
import org.springframework.http.MediaType
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.client.ClientHttpResponse
import org.springframework.stereotype.Component
import com.treasure.treasurebackend.util.Constants.BEARER_PREFIX
import com.treasure.treasurebackend.util.Constants.HEADER_AUTHORIZATION
import com.treasure.treasurebackend.util.Constants.HEADER_CLIENT_ID

@Component
class IgdbAuthInterceptor(
    private val tokenService: TwitchTokenService,
    @Value("\${twitch.client-id}") private val clientId: String
) : ClientHttpRequestInterceptor {

    override fun intercept(
        request: HttpRequest,
        body: ByteArray,
        execution: ClientHttpRequestExecution
    ): ClientHttpResponse {

        // This silently grabs the token from Redis, or fetches a new one if needed!
        val token = tokenService.getValidAccessToken()

        request.headers.add(HEADER_CLIENT_ID, clientId)
        request.headers.add(HEADER_AUTHORIZATION, "${BEARER_PREFIX}$token")
        request.headers.add(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)

        return execution.execute(request, body)
    }
}