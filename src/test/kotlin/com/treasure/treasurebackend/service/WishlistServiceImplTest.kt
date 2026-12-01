package com.treasure.treasurebackend.service

import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.WishlistItem
import com.treasure.treasurebackend.repository.GameRepository
import com.treasure.treasurebackend.repository.UserRepository
import com.treasure.treasurebackend.repository.WishlistItemRepository
import com.treasure.treasurebackend.service.impl.WishlistServiceImpl
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.ValueOperations
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WishlistServiceImplTest {

    private val wishlistRepository: WishlistItemRepository = mockk()
    private val userRepository: UserRepository = mockk()
    private val redisTemplate: StringRedisTemplate = mockk()
    private val valueOps: ValueOperations<String, String> = mockk()
    private val gameRepository: GameRepository = mockk()
    private val gameService: GameService = mockk()

    private lateinit var service: WishlistServiceImpl

    private fun game(id: String, title: String = "Title $id") = GameEntity(
        id = id,
        title = title,
        thumbnail = null,
        primaryStore = null,
        originalPrice = null,
        currentPrice = null,
        discountPercent = null,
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
        platforms = null,
        systemRequirements = null,
        otherStores = null
    )

    @BeforeEach
    fun setUp() {
        every { redisTemplate.opsForValue() } returns valueOps
        service = WishlistServiceImpl(
            wishlistRepository = wishlistRepository,
            userRepository = userRepository,
            redisTemplate = redisTemplate,
            gameRepository = gameRepository,
            gameService = gameService
        )
    }

    @Test
    fun `toggleWishlist removes existing item when already wishlisted`() = runTest {
        val user = User(id = 10L, email = "gamer@treasure.dev")
        val existing = WishlistItem(id = 77L, user = user, gameId = "game-1")
        every { wishlistRepository.findByUserIdAndGameId(10L, "game-1") } returns existing
        every { wishlistRepository.delete(existing) } just runs

        val result = service.toggleWishlist(10L, "game-1")

        assertEquals("Removed from wishlist", result)
        verify(exactly = 1) { wishlistRepository.delete(existing) }
        verify(exactly = 0) { wishlistRepository.save(any()) }
    }

    @Test
    fun `toggleWishlist saves new WishlistItem when not yet wishlisted`() = runTest {
        val userProxy = User(id = 10L, email = "gamer@treasure.dev")
        val savedSlot = slot<WishlistItem>()
        every { wishlistRepository.findByUserIdAndGameId(10L, "game-2") } returns null
        every { userRepository.getReferenceById(10L) } returns userProxy
        every { wishlistRepository.save(capture(savedSlot)) } answers { firstArg() }

        val result = service.toggleWishlist(10L, "game-2")

        assertEquals("Added to wishlist", result)
        assertEquals("game-2", savedSlot.captured.gameId)
        assertEquals(10L, savedSlot.captured.user.id)
    }

    @Test
    fun `getWishlistPrices returns cached Redis prices and skips cache misses`() = runTest {
        every { wishlistRepository.findGameIdsByUserId(10L) } returns listOf("g1", "g2", "g3")
        every { valueOps.get("wishlist:price:g1") } returns """{"current":199}"""
        every { valueOps.get("wishlist:price:g2") } returns null
        every { valueOps.get("wishlist:price:g3") } returns """{"current":499}"""

        val prices = service.getWishlistPrices(10L)

        assertEquals(
            mapOf(
                "g1" to """{"current":199}""",
                "g3" to """{"current":499}"""
            ),
            prices
        )
    }

    @Test
    fun `getDetailedWishlist returns emptyList early when wishlist has no games`() = runTest {
        every { wishlistRepository.findGameIdsByUserId(10L) } returns emptyList()

        val result = service.getDetailedWishlist(10L)

        assertTrue(result.isEmpty())
        verify(exactly = 0) { gameRepository.findAllById(any()) }
        coVerify(exactly = 0) { gameService.mergeAndSaveGames(any()) }
    }

    @Test
    fun `getDetailedWishlist returns existing games directly without self-healing when all exist`() = runTest {
        val existing = listOf(game("g1", "Hades"), game("g2", "Celeste"))
        every { wishlistRepository.findGameIdsByUserId(10L) } returns listOf("g1", "g2")
        every { gameRepository.findAllById(listOf("g1", "g2")) } returns existing

        val result = service.getDetailedWishlist(10L)

        assertEquals(existing, result)
        coVerify(exactly = 0) { gameService.mergeAndSaveGames(any()) }
    }

    @Test
    fun `getDetailedWishlist self-heals missing games via GameService mergeAndSaveGames`() = runTest {
        val existingGame = game("g1", "Hades")
        val healedGame = game("g2", "Restoring Data...")
        val missingSlot = slot<List<GameEntity>>()

        every { wishlistRepository.findGameIdsByUserId(10L) } returns listOf("g1", "g2")
        every { gameRepository.findAllById(listOf("g1", "g2")) } returns listOf(existingGame)
        coEvery { gameService.mergeAndSaveGames(capture(missingSlot)) } returns listOf(healedGame)

        val result = service.getDetailedWishlist(10L)

        assertEquals(2, result.size)
        assertEquals(listOf("g2"), missingSlot.captured.map { it.id })
        assertEquals("Restoring Data...", missingSlot.captured.first().title)
        assertTrue(result.any { it.id == "g1" } && result.any { it.id == "g2" })
    }
}
