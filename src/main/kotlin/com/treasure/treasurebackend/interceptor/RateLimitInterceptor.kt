package com.treasure.treasurebackend.interceptor

import io.github.bucket4j.Bandwidth
import io.github.bucket4j.BucketConfiguration
import io.github.bucket4j.Refill
import io.github.bucket4j.redis.lettuce.cas.LettuceBasedProxyManager
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerInterceptor
import java.time.Duration

@Component
class RateLimitInterceptor (private val proxyManager: LettuceBasedProxyManager<ByteArray>
): HandlerInterceptor{
    override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
        // 1. Identify the user. We use IP address for unauthenticated public endpoints.
        val clientIp = request.getHeader("X-Forwarded-For") ?: request.remoteAddr
        val bucketKey = "rate_limit:ip:$clientIp".toByteArray()

        // 2. Define the Rule: Capacity of 5 tokens, Refilling 2 tokens every 1 second
        val configuration = BucketConfiguration.builder()
            .addLimit(Bandwidth.builder().capacity(5).refillGreedy(2, Duration.ofSeconds(1)).build())
            .build()

        // 3. Fetch their specific bucket from Redis
        val bucket = proxyManager.builder().build(bucketKey, configuration)

        // 4. Try to consume 1 token
        val probe = bucket.tryConsumeAndReturnRemaining(1)

        if (probe.isConsumed) {
            // Success! Add headers to tell the client how many requests they have left
            response.addHeader("X-RateLimit-Remaining", probe.remainingTokens.toString())
            return true // Let the request reach the Controller
        } else {
            // Rejected! Send a 429 Too Many Requests error
            response.status = HttpStatus.TOO_MANY_REQUESTS.value()
            response.contentType = "application/json"
            response.writer.write("""{"error": "Rate limit exceeded. Try again later."}""")
            return false // Block the request immediately
        }

    }
}