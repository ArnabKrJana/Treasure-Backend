package com.treasure.treasurebackend.client.interceptor

import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.client.ClientHttpResponse
import org.springframework.stereotype.Component
import java.net.URI

/**
 * Spring HTTP client interceptor for outgoing requests to the IsThereAnyDeal (ITAD) API.
 *
 * Normalizes comma-separated query parameters (converting URL-encoded `%2C` back to `,`)
 * and injects the configured ITAD API key as a query parameter into the request URI.
 *
 * @property apiKey Configured API key string for IsThereAnyDeal authentication.
 */
@Component
class ItadAuthInterceptor(
    @Value("\${itad.api-key}") private val apiKey: String
) : ClientHttpRequestInterceptor {

    /**
     * Intercepts outgoing HTTP calls to ITAD, rewrites the request URI with normalized parameters
     * and the appended API key, and continues execution.
     *
     * @param request The outgoing HTTP request.
     * @param body The request body payload bytes.
     * @param execution The request execution context chain.
     * @return The [ClientHttpResponse] received from the server.
     */
    override fun intercept(
        request: HttpRequest,
        body: ByteArray,
        execution: ClientHttpRequestExecution
    ): ClientHttpResponse {
        val originalUri = request.uri.toString().replace("%2C", ",")

        val appendChar = if (originalUri.contains("?")) "&" else "?"
        val safeUri = URI.create("$originalUri${appendChar}key=$apiKey")

        val modifiedRequest = object : HttpRequest by request {
            override fun getURI() = safeUri
        }

        return execution.execute(modifiedRequest, body)
    }
}
