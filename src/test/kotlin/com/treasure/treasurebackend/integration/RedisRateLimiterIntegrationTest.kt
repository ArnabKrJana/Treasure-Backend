package com.treasure.treasurebackend.integration

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.UUID

class RedisRateLimiterIntegrationTest : BaseIntegrationTest() {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Test
    fun `Bucket4j and Redis enforce capacity of 5 and return 429 on 6th request`() {
        val uniqueIp = "198.51.100.${UUID.randomUUID().toString().take(6)}"

        // First 5 requests pass RateLimitInterceptor (returning 401 from AuthController unsupported provider)
        for (attempt in 1..5) {
            val expectedRemaining = (5 - attempt).toString()
            mockMvc.perform(
                post("/auth/github")
                    .header("X-Forwarded-For", uniqueIp)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"idToken": "dummy"}""")
            )
                .andExpect(status().isUnauthorized)
                .andExpect(header().string("X-RateLimit-Remaining", expectedRemaining))
        }

        // 6th rapid request hits real Redis Bucket4j quota limit
        mockMvc.perform(
            post("/auth/github")
                .header("X-Forwarded-For", uniqueIp)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"idToken": "dummy"}""")
        )
            .andExpect(status().isTooManyRequests)
            .andExpect(header().exists("X-RateLimit-Retry-After"))
            .andExpect(jsonPath("$.error").value("Rate limit exceeded. Try again later."))
    }
}
