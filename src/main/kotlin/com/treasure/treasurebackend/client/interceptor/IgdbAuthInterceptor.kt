package com.treasure.treasurebackend.client.interceptor

import com.treasure.treasurebackend.service.TwitchTokenService
import com.treasure.treasurebackend.util.Constants.BEARER_PREFIX
import com.treasure.treasurebackend.util.Constants.HEADER_AUTHORIZATION
import com.treasure.treasurebackend.util.Constants.HEADER_CLIENT_ID
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpRequest
import org.springframework.http.MediaType
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.client.ClientHttpResponse
import org.springframework.stereotype.Component

/**
 * Spring HTTP client interceptor for outgoing requests to the IGDB API.
 *
 * Automatically injects the Twitch `Client-ID`, the active OAuth2 `Bearer` access token
 * obtained via [TwitchTokenService], and the JSON `Accept` header into every request.
 *
 * @property tokenService The service used to obtain a valid, cached Twitch/IGDB access token.
 * @property clientId The configured Twitch application Client ID.
 */
@Component
class IgdbAuthInterceptor(
    private val tokenService: TwitchTokenService,
    @Value("\${twitch.client-id}") private val clientId: String
) : ClientHttpRequestInterceptor {

    /**
     * Intercepts outgoing requests to IGDB, populates required authentication and content headers,
     * and continues the execution chain.
     *
     * @param request The outgoing HTTP request.
     * @param body The request body payload bytes.
     * @param execution The request execution context chain.
     * @return The [ClientHttpResponse] received from the IGDB endpoint.
     */
    override fun intercept(
        request: HttpRequest,
        body: ByteArray,
        execution: ClientHttpRequestExecution
    ): ClientHttpResponse {
        val token = tokenService.getValidAccessToken()

        request.headers.add(HEADER_CLIENT_ID, clientId)
        request.headers.add(HEADER_AUTHORIZATION, "${BEARER_PREFIX}$token")
        request.headers.add(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)

        return execution.execute(request, body)
    }
}
