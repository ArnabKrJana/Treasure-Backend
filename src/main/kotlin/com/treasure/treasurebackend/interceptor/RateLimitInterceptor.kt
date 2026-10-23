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

/**
 * Spring Web MVC [HandlerInterceptor] implementing distributed rate limiting via Bucket4j and Redis.
 *
 * Enforces per-client request quotas using a token bucket algorithm:
 * - Authenticated users are rate-limited based on their unique user ID (`rate_limit:user:{userId}`).
 * - Unauthenticated or anonymous clients are rate-limited based on IP address (`rate_limit:ip:{ip}`).
 *
 * Injects rate-limit metadata headers (`X-RateLimit-Remaining`, `X-RateLimit-Retry-After`) and
 * short-circuits excessive requests with an HTTP 429 Too Many Requests response.
 *
 * @property proxyManager Lettuce Redis CAS proxy manager for distributed bucket coordination.
 * @property capacity Maximum token bucket capacity defining burst allowance.
 * @property refill Number of tokens refilled every 1 second into the bucket.
 */
@Component
class RateLimitInterceptor(
    private val proxyManager: LettuceBasedProxyManager<ByteArray>,
    @Value("\${rate-limit.capacity:5}") private val capacity: Long,
    @Value("\${rate-limit.refill:2}") private val refill: Long
) : HandlerInterceptor {

    /**
     * Intercepts incoming HTTP requests to evaluate client token bucket availability prior to controller invocation.
     *
     * Resolves the client identity from the security context or network IP, checks token availability in Redis,
     * decrements a token on success, or terminates the request with HTTP 429 if the quota has been exceeded.
     *
     * @param request The current HTTP request.
     * @param response The current HTTP response.
     * @param handler Chosen handler for execution at this point.
     * @return `true` if the request is permitted to proceed, `false` if rejected due to rate limiting.
     */
    override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
        val authentication = SecurityContextHolder.getContext().authentication
        val bucketKey = if (authentication != null && authentication.principal is User) {
            val user = authentication.principal as User
            "rate_limit:user:${user.id}".toByteArray()
        } else {
            val clientIp = request.getHeader("X-Forwarded-For") ?: request.remoteAddr
            "rate_limit:ip:$clientIp".toByteArray()
        }

        val configuration = BucketConfiguration.builder()
            .addLimit(Bandwidth.builder().capacity(capacity).refillGreedy(refill, Duration.ofSeconds(1)).build())
            .build()

        val bucket = proxyManager.builder().build(bucketKey) {
            configuration
        }

        val probe = bucket.tryConsumeAndReturnRemaining(1)

        if (probe.isConsumed) {
            response.addHeader("X-RateLimit-Remaining", probe.remainingTokens.toString())
            return true
        } else {
            val waitForRefill = probe.nanosToWaitForRefill / 1_000_000_000
            response.addHeader("X-RateLimit-Retry-After", waitForRefill.toString())
            response.status = HttpStatus.TOO_MANY_REQUESTS.value()
            response.contentType = "application/json"
            response.writer.write("""{"error": "Rate limit exceeded. Try again later."}""")
            return false
        }
    }
}
