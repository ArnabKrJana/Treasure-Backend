package com.treasure.treasurebackend.unit

import com.treasure.treasurebackend.util.extractAccessToken
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockHttpServletRequest
import kotlin.test.assertEquals

class HttpUtilsTest {

    @Test
    fun `extractAccessToken returns stripped JWT when Authorization header starts with Bearer`() {
        val request = MockHttpServletRequest().apply {
            addHeader("Authorization", "Bearer abc.def.ghi")
        }

        assertEquals("abc.def.ghi", request.extractAccessToken())
    }

    @Test
    fun `extractAccessToken returns empty string when Authorization header is absent`() {
        val request = MockHttpServletRequest()

        assertEquals("", request.extractAccessToken())
    }

    @Test
    fun `extractAccessToken returns empty string when Authorization header uses non-Bearer scheme`() {
        val request = MockHttpServletRequest().apply {
            addHeader("Authorization", "Basic dXNlcjpwYXNz")
        }

        assertEquals("", request.extractAccessToken())
    }
}
