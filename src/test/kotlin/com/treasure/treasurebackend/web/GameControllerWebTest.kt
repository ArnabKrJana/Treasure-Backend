package com.treasure.treasurebackend.web

import com.treasure.treasurebackend.controller.GameController
import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.Role
import com.treasure.treasurebackend.entity.enums.UserStatus
import com.treasure.treasurebackend.service.GameService
import com.treasure.treasurebackend.util.DealCategory
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.data.redis.core.ValueOperations
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.request
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(GameController::class)
class GameControllerWebTest : BaseWebMvcTest() {

    @MockitoBean
    private lateinit var gameService: GameService

    @Suppress("UNCHECKED_CAST")
    private fun authenticatedToken(): String {
        val user = User(id = 20L, email = "player@treasure.dev", role = Role.USER, status = UserStatus.ACTIVE)
        val token = jwtService.generateAccessToken(user)
        val valueOps = Mockito.mock(ValueOperations::class.java) as ValueOperations<String, Any>
        Mockito.`when`(redisTemplate.hasKey("blacklist:$token")).thenReturn(false)
        Mockito.`when`(redisTemplate.opsForValue()).thenReturn(valueOps)
        Mockito.`when`(valueOps.get("user:20")).thenReturn(user)
        return token
    }

    private fun sampleGame(id: String, title: String) = GameEntity(
        id = id,
        title = title,
        thumbnail = "https://img/$id.jpg",
        primaryStore = "Steam",
        originalPrice = 40.0,
        currentPrice = 10.0,
        discountPercent = 75,
        upVotes = null,
        upVoteColor = null,
        expectedReleaseDate = null,
        hypeScore = null,
        description = null,
        developer = null,
        publisher = null,
        franchise = null,
        releaseDate = null,
        maturityRating = null,
        trailerUrl = null,
        screenshots = null,
        genres = null,
        platforms = listOf("windows"),
        systemRequirements = null,
        otherStores = null,
        categories = mutableSetOf(DealCategory.HOT_DEALS)
    )

    @Test
    fun `GET games deals requires authentication`() {
        mockMvc.perform(get("/games/deals?category=HOT_DEALS"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `GET games deals serializes Spring Page via VIA_DTO mode`() {
        val token = authenticatedToken()
        val page = PageImpl(
            listOf(sampleGame("g1", "Hollow Knight")),
            PageRequest.of(0, 40),
            1L
        )
        runBlocking {
            Mockito.`when`(gameService.getItadDealsPaged("HOT_DEALS", 0, 40)).thenReturn(page)
        }

        val asyncResult = mockMvc.perform(
            get("/games/deals?category=HOT_DEALS")
                .header("Authorization", "Bearer $token")
        )
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(asyncResult))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.content[0].id").value("g1"))
            .andExpect(jsonPath("$.content[0].title").value("Hollow Knight"))
            .andExpect(jsonPath("$.page.totalElements").value(1))
    }

    @Test
    fun `GET games details hides internal exceptions behind sanitized 500 JSON`() {
        val token = authenticatedToken()
        runBlocking {
            Mockito.`when`(gameService.getEnrichedGameDetails("bad-id"))
                .thenThrow(RuntimeException("Sensitive SQL trace here"))
        }

        val asyncResult = mockMvc.perform(
            get("/games/bad-id/details")
                .header("Authorization", "Bearer $token")
        )
            .andExpect(request().asyncStarted())
            .andReturn()

        mockMvc.perform(asyncDispatch(asyncResult))
            .andExpect(status().isInternalServerError)
            .andExpect(jsonPath("$.error").value("An unexpected internal server error occurred"))
    }
}
