package com.treasure.treasurebackend.interceptor

import com.treasure.treasurebackend.entity.User
import io.github.bucket4j.Bandwidth
import io.github.bucket4j.BucketConfiguration
import io.github.bucket4j.Refill
import io.github.bucket4j.redis.lettuce.cas.LettuceBasedProxyManager
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerInterceptor
import java.time.Duration

@Component
class RateLimitInterceptor(
    private val proxyManager: LettuceBasedProxyManager<ByteArray>,
    @Value("\${rate-limit.capacity:5}") private val capacity: Long,
    @Value("\${rate-limit.refill:2}") private val refill: Long
) : HandlerInterceptor {
    override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
        // 1. Identify the user. We use IP address for unauthenticated public endpoints. and userId for authenticated one
        //authentication object from security context holder
        val authentication = SecurityContextHolder.getContext().authentication
        val bucketKey = if (authentication != null && authentication.principal is User) {
            val user = authentication.principal as User
            "rate_limit:user:${user.id}".toByteArray()
        } else {
            val clientIp = request.getHeader("X-Forwarded-For") ?: request.remoteAddr
            "rate_limit:ip:$clientIp".toByteArray()
        }
        // 2. Define the Rule: Capacity of 5 tokens, Refilling 2 tokens every 1 second
        val configuration = BucketConfiguration.builder()
            .addLimit(Bandwidth.builder().capacity(capacity).refillGreedy(refill, Duration.ofSeconds(1)).build())
            .build()

        // 3. Fetch their specific bucket from Redis
        // New, Best-Practice Way
        val bucket = proxyManager.builder().build(bucketKey) {
          configuration
        }

        // 4. Try to consume 1 token
        val probe = bucket.tryConsumeAndReturnRemaining(1)

        if (probe.isConsumed) {
            // Success! Add headers to tell the client how many requests they have left
            response.addHeader("X-RateLimit-Remaining", probe.remainingTokens.toString())
            return true // Let the request reach the Controller
        } else {
            // Rejected! Send a 429 Too Many Requests error
            val waitForRefill = probe.nanosToWaitForRefill / 1_000_000_000
            response.addHeader("X-RateLimit-Retry-After", waitForRefill.toString())
            response.status = HttpStatus.TOO_MANY_REQUESTS.value()
            response.contentType = "application/json"
            response.writer.write("""{"error": "Rate limit exceeded. Try again later."}""")
            return false // Block the request immediately
        }

    }
}