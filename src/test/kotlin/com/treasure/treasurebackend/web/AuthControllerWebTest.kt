package com.treasure.treasurebackend.web

import com.treasure.treasurebackend.controller.AuthController
import com.treasure.treasurebackend.dto.AuthResponse
import com.treasure.treasurebackend.dto.UserDto
import com.treasure.treasurebackend.entity.enums.Role
import com.treasure.treasurebackend.service.AuthService
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(AuthController::class)
class AuthControllerWebTest : BaseWebMvcTest() {

    @MockitoBean
    private lateinit var authService: AuthService

    @Test
    fun `POST auth google with blank idToken returns 400 validation details`() {
        mockMvc.perform(
            post("/auth/google")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"idToken": "   "}""")
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.error").value("Validation Failed"))
            .andExpect(jsonPath("$.details.idToken").value("idToken cannot be empty"))
    }

    @Test
    fun `POST auth with unsupported provider returns 401 from GlobalExceptionHandler`() {
        mockMvc.perform(
            post("/auth/github")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"idToken": "valid-token"}""")
        )
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.error").value("Unsupported provider: github"))
    }

    @Test
    fun `POST auth google succeeds without authentication and returns AuthResponse JSON`() {
        val authResponse = AuthResponse(
            accessToken = "jwt-access-123",
            refreshToken = "refresh-456",
            user = UserDto(
                id = 1L,
                email = "player@treasure.dev",
                fullName = "Player One",
                profilePicture = null,
                role = Role.USER
            )
        )
        Mockito.`when`(authService.loginWithGoogle("google-id-token")).thenReturn(authResponse)

        mockMvc.perform(
            post("/auth/google")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"idToken": "google-id-token"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.accessToken").value("jwt-access-123"))
            .andExpect(jsonPath("$.refreshToken").value("refresh-456"))
            .andExpect(jsonPath("$.user.email").value("player@treasure.dev"))
    }

    @Test
    fun `POST auth refresh extracts Bearer token and delegates to authService`() {
        val refreshed = AuthResponse(
            accessToken = "new-access",
            refreshToken = "new-refresh",
            user = UserDto(1L, "player@treasure.dev", "Player", null, Role.USER)
        )
        Mockito.`when`(authService.refreshSession("old-refresh", "old-jwt")).thenReturn(refreshed)

        mockMvc.perform(
            post("/auth/refresh")
                .header("Authorization", "Bearer old-jwt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"refreshToken": "old-refresh"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.accessToken").value("new-access"))
            .andExpect(jsonPath("$.refreshToken").value("new-refresh"))

        Mockito.verify(authService).refreshSession("old-refresh", "old-jwt")
    }

    @Test
    fun `POST auth logout revokes refresh token and returns confirmation message`() {
        mockMvc.perform(
            post("/auth/logout")
                .header("Authorization", "Bearer active-jwt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"refreshToken": "my-refresh"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.message").value("Successfully logged out"))

        Mockito.verify(authService).logout("my-refresh", "active-jwt")
    }
}
