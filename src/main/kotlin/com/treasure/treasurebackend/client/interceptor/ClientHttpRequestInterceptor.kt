package com.treasure.treasurebackend.client.interceptor

import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.client.ClientHttpResponse
import org.springframework.stereotype.Component
import org.springframework.web.util.UriComponentsBuilder

@Component
class ItadAuthInterceptor(
    @Value("\${itad.api-key}") private val apiKey: String
) : ClientHttpRequestInterceptor {

    override fun intercept(
        request: HttpRequest,
        body: ByteArray,
        execution: ClientHttpRequestExecution
    ): ClientHttpResponse {
        // Append the API key to every outgoing request automatically
        val modifiedUri = UriComponentsBuilder.fromUri(request.uri)
            .queryParam("key", apiKey)
            .build()
            .toUri()

        // Create a new request with the modified URI
        val modifiedRequest = object : HttpRequest by request {
            override fun getURI() = modifiedUri
        }

        return execution.execute(modifiedRequest, body)
    }
}