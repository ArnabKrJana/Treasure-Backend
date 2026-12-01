package com.treasure.treasurebackend.web

import com.treasure.treasurebackend.controller.UserController
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.Role
import com.treasure.treasurebackend.entity.enums.UserStatus
import com.treasure.treasurebackend.service.AuthService
import com.treasure.treasurebackend.service.DriveSyncService
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.data.redis.core.ValueOperations
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(UserController::class)
class UserControllerWebTest : BaseWebMvcTest() {

    @MockitoBean
    private lateinit var authService: AuthService

    @MockitoBean
    private lateinit var driveSyncService: DriveSyncService

    @Suppress("UNCHECKED_CAST")
    private fun authenticatedUser(): Pair<User, String> {
        val user = User(id = 30L, email = "drive@treasure.dev", role = Role.USER, status = UserStatus.ACTIVE)
        val token = jwtService.generateAccessToken(user)
        val valueOps = Mockito.mock(ValueOperations::class.java) as ValueOperations<String, Any>
        Mockito.`when`(redisTemplate.hasKey("blacklist:$token")).thenReturn(false)
        Mockito.`when`(redisTemplate.opsForValue()).thenReturn(valueOps)
        Mockito.`when`(valueOps.get("user:30")).thenReturn(user)
        return user to token
    }

    @Test
    fun `POST drive sync with empty items list returns 400 validation error`() {
        val (_, token) = authenticatedUser()

        mockMvc.perform(
            post("/users/me/drive/sync")
                .header("Authorization", "Bearer $token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"items": []}""")
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.error").value("Validation Failed"))
            .andExpect(jsonPath("$.details.items").value("Items list cannot be empty"))
    }

    @Test
    fun `POST drive sync with valid payload returns 202 Accepted`() {
        val (user, token) = authenticatedUser()
        runBlocking {
            Mockito.`when`(driveSyncService.queueImagesForSync(Mockito.eq(user) ?: user, anyKotlin()))
                .thenReturn("Successfully queued 1 images for Google Drive upload.")
        }

        val asyncResult = mockMvc.perform(
            post("/users/me/drive/sync")
                .header("Authorization", "Bearer $token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"items": [{"gameId": "g1", "imageUrl": "https://img/1.jpg"}]}""")
        )
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(asyncResult))
            .andExpect(status().isAccepted)
            .andExpect(jsonPath("$.message").value("Successfully queued 1 images for Google Drive upload."))
    }

    @Test
    fun `DELETE users me deletes account and returns confirmation`() {
        val (user, token) = authenticatedUser()

        mockMvc.perform(
            delete("/users/me")
                .header("Authorization", "Bearer $token")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.message").value("Account successfully deleted"))

        Mockito.verify(authService).deleteAccount(user, token)
    }
}
