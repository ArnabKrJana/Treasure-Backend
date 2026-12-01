package com.treasure.treasurebackend.web

import com.treasure.treasurebackend.controller.AdminController
import com.treasure.treasurebackend.controller.WishlistController
import com.treasure.treasurebackend.dto.PlatformStatsDto
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.Role
import com.treasure.treasurebackend.entity.enums.UserStatus
import com.treasure.treasurebackend.service.AdminService
import com.treasure.treasurebackend.service.WishlistItemService
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.data.redis.core.ValueOperations
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.Optional

@WebMvcTest(controllers = [WishlistController::class, AdminController::class])
class SecurityAndJwtFilterWebTest : BaseWebMvcTest() {

    @MockitoBean
    private lateinit var wishlistService: WishlistItemService

    @MockitoBean
    private lateinit var adminService: AdminService

    @Suppress("UNCHECKED_CAST")
    private fun stubUserLookup(user: User, token: String, blacklisted: Boolean = false) {
        val valueOps = Mockito.mock(ValueOperations::class.java) as ValueOperations<String, Any>
        Mockito.`when`(redisTemplate.hasKey("blacklist:$token")).thenReturn(blacklisted)
        Mockito.`when`(redisTemplate.opsForValue()).thenReturn(valueOps)
        Mockito.`when`(valueOps.get("user:${user.id}")).thenReturn(null)
        Mockito.`when`(userRepository.findById(user.id)).thenReturn(Optional.of(user))
    }

    @Test
    fun `unauthenticated request to protected endpoint returns 401 Unauthorized`() {
        mockMvc.perform(get("/users/wishlist"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `blacklisted JWT is rejected by JwtAuthenticationFilter with 401`() {
        val user = User(id = 10L, email = "user@treasure.dev", role = Role.USER)
        val token = jwtService.generateAccessToken(user)
        stubUserLookup(user, token, blacklisted = true)

        mockMvc.perform(
            get("/users/wishlist")
                .header("Authorization", "Bearer $token")
        )
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `banned user JWT is rejected by JwtAuthenticationFilter with 403 Forbidden`() {
        val banned = User(id = 11L, email = "banned@treasure.dev", role = Role.USER, status = UserStatus.BANNED)
        val token = jwtService.generateAccessToken(banned)
        stubUserLookup(banned, token)

        mockMvc.perform(
            get("/users/wishlist")
                .header("Authorization", "Bearer $token")
        )
            .andExpect(status().isForbidden)
    }

    @Test
    fun `active USER with valid JWT accesses suspend wishlist endpoint through asyncDispatch`() {
        val user = User(id = 12L, email = "gamer@treasure.dev", role = Role.USER, status = UserStatus.ACTIVE)
        val token = jwtService.generateAccessToken(user)
        stubUserLookup(user, token)

        runBlocking {
            Mockito.`when`(wishlistService.getWishlistGames(user)).thenReturn(listOf("game-1", "game-2"))
        }

        val asyncResult = mockMvc.perform(
            get("/users/wishlist")
                .header("Authorization", "Bearer $token")
        )
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(asyncResult))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0]").value("game-1"))
            .andExpect(jsonPath("$[1]").value("game-2"))
    }

    @Test
    fun `regular USER calling admin stats endpoint is denied with 403 Forbidden`() {
        val regularUser = User(id = 13L, email = "regular@treasure.dev", role = Role.USER, status = UserStatus.ACTIVE)
        val token = jwtService.generateAccessToken(regularUser)
        stubUserLookup(regularUser, token)

        val asyncResult = mockMvc.perform(
            get("/admin/stats")
                .header("Authorization", "Bearer $token")
        )
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(asyncResult))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.error").value("Access denied"))
    }

    @Test
    fun `ADMIN user calling admin stats endpoint succeeds with 200 and stats payload`() {
        val admin = User(id = 1L, email = "admin@treasure.dev", role = Role.ADMIN, status = UserStatus.ACTIVE)
        val token = jwtService.generateAccessToken(admin)
        stubUserLookup(admin, token)

        runBlocking {
            Mockito.`when`(adminService.getPlatformStatistics()).thenReturn(
                PlatformStatsDto(
                    totalUsers = 50,
                    totalBannedUsers = 1,
                    totalAdmins = 2,
                    totalWishlistedGames = 120,
                    totalGamesInDatabase = 300
                )
            )
        }

        val asyncResult = mockMvc.perform(
            get("/admin/stats")
                .header("Authorization", "Bearer $token")
        )
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(asyncResult))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.totalUsers").value(50))
            .andExpect(jsonPath("$.totalGamesInDatabase").value(300))
    }
}
