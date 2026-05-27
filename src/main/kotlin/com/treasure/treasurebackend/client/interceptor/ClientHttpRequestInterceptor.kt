package com.treasure.treasurebackend.client.interceptor

import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.client.ClientHttpResponse
import org.springframework.stereotype.Component
import java.net.URI

@Component
class ItadAuthInterceptor(
    @Value("\${itad.api-key}") private val apiKey: String
) : ClientHttpRequestInterceptor {

    override fun intercept(
        request: HttpRequest,
        body: ByteArray,
        execution: ClientHttpRequestExecution
    ): ClientHttpResponse {

//        val originalUri = request.uri.toString()
//        val appendChar = if (originalUri.contains("?")) "&" else "?"
//        val safeUri = URI.create("$originalUri${appendChar}key=$apiKey")
//
//        val modifiedRequest = object : HttpRequest by request {
//            override fun getURI() = safeUri
//        }
//
//        return execution.execute(modifiedRequest, body)

        val originalUri = request.uri.toString().replace("%2C", ",")

        val appendChar = if (originalUri.contains("?")) "&" else "?"
        val safeUri = URI.create("$originalUri${appendChar}key=$apiKey")

        val modifiedRequest = object : HttpRequest by request {
            override fun getURI() = safeUri
        }

        return execution.execute(modifiedRequest, body)
    }
}