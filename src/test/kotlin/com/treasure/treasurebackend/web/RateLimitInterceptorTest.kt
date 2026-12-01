package com.treasure.treasurebackend.web

import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.interceptor.RateLimitInterceptor
import io.github.bucket4j.BucketConfiguration
import io.github.bucket4j.ConsumptionProbe
import io.github.bucket4j.distributed.BucketProxy
import io.github.bucket4j.distributed.proxy.RemoteBucketBuilder
import io.github.bucket4j.redis.lettuce.cas.LettuceBasedProxyManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import java.util.function.Supplier
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RateLimitInterceptorTest {

    private val proxyManager: LettuceBasedProxyManager<ByteArray> = mockk()
    private val bucketBuilder: RemoteBucketBuilder<ByteArray> = mockk()
    private val bucketProxy: BucketProxy = mockk()

    private val interceptor = RateLimitInterceptor(
        proxyManager = proxyManager,
        capacity = 60L,
        refill = 10L
    )

    @AfterEach
    fun clearSecurityContext() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `preHandle allows request, sets X-RateLimit-Remaining, and uses IP key for anonymous clients`() {
        val keySlot = slot<ByteArray>()
        val probe = mockk<ConsumptionProbe>()
        every { probe.isConsumed } returns true
        every { probe.remainingTokens } returns 59L
        every { proxyManager.builder() } returns bucketBuilder
        every { bucketBuilder.build(capture(keySlot), any<Supplier<BucketConfiguration>>()) } returns bucketProxy
        every { bucketProxy.tryConsumeAndReturnRemaining(1L) } returns probe

        val request = MockHttpServletRequest().apply {
            addHeader("X-Forwarded-For", "203.0.113.42")
        }
        val response = MockHttpServletResponse()

        val allowed = interceptor.preHandle(request, response, Any())

        assertTrue(allowed)
        assertEquals("59", response.getHeader("X-RateLimit-Remaining"))
        assertEquals("rate_limit:ip:203.0.113.42", String(keySlot.captured))
    }

    @Test
    fun `preHandle blocks request with 429 JSON and uses user key for authenticated User`() {
        val user = User(id = 77L, email = "gamer@treasure.dev")
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(user, null, emptyList())

        val keySlot = slot<ByteArray>()
        val probe = mockk<ConsumptionProbe>()
        every { probe.isConsumed } returns false
        every { probe.nanosToWaitForRefill } returns 5_000_000_000L
        every { proxyManager.builder() } returns bucketBuilder
        every { bucketBuilder.build(capture(keySlot), any<Supplier<BucketConfiguration>>()) } returns bucketProxy
        every { bucketProxy.tryConsumeAndReturnRemaining(1L) } returns probe

        val request = MockHttpServletRequest()
        val response = MockHttpServletResponse()

        val allowed = interceptor.preHandle(request, response, Any())

        assertFalse(allowed)
        assertEquals(429, response.status)
        assertEquals("5", response.getHeader("X-RateLimit-Retry-After"))
        assertEquals("application/json", response.contentType)
        assertEquals("""{"error": "Rate limit exceeded. Try again later."}""", response.contentAsString)
        assertEquals("rate_limit:user:77", String(keySlot.captured))
    }
}
