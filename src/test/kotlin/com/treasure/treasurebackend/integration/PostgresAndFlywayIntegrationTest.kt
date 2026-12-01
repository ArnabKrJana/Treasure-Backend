package com.treasure.treasurebackend.integration

import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.entity.StoreDeal
import com.treasure.treasurebackend.entity.SystemRequirement
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.WishlistItem
import com.treasure.treasurebackend.repository.GameRepository
import com.treasure.treasurebackend.repository.UserRepository
import com.treasure.treasurebackend.repository.WishlistItemRepository
import com.treasure.treasurebackend.util.DealCategory
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PostgresAndFlywayIntegrationTest : BaseIntegrationTest() {

    @Autowired
    private lateinit var gameRepository: GameRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var wishlistItemRepository: WishlistItemRepository

    @BeforeEach
    fun cleanDatabase() {
        wishlistItemRepository.deleteAll()
        userRepository.deleteAll()
        gameRepository.deleteAll()
    }

    private fun game(id: String, category: DealCategory) = GameEntity(
        id = id,
        title = "Title $id",
        thumbnail = "https://cdn.example/$id.jpg",
        primaryStore = "Steam",
        originalPrice = 59.99,
        currentPrice = 29.99,
        discountPercent = 50,
        upVotes = null,
        upVoteColor = null,
        expectedReleaseDate = null,
        hypeScore = null,
        description = "An epic adventure",
        developer = "Indie Studio",
        publisher = "Indie Publisher",
        franchise = null,
        releaseDate = "2026-01-01",
        maturityRating = "16",
        trailerUrl = "https://cdn.example/trailer.m3u8",
        screenshots = listOf("https://cdn.example/s1.jpg", "https://cdn.example/s2.jpg"),
        genres = listOf("Action", "RPG"),
        platforms = listOf("windows", "linux"),
        systemRequirements = listOf(
            SystemRequirement("OS", "Windows 10", "Minimum"),
            SystemRequirement("Memory", "16 GB RAM", "Maximum")
        ),
        otherStores = listOf(
            StoreDeal("Steam", "https://store.steampowered.com/app/1", 59.99, 29.99)
        ),
        categories = mutableSetOf(category)
    )

    @Test
    fun `persists and deserializes PostgreSQL JSONB columns through Flyway schema`() {
        gameRepository.save(game("jsonb-1", DealCategory.HOT_DEALS))

        val loaded = gameRepository.findById("jsonb-1").orElseThrow()

        assertEquals(listOf("https://cdn.example/s1.jpg", "https://cdn.example/s2.jpg"), loaded.screenshots)
        assertEquals(listOf("Action", "RPG"), loaded.genres)
        assertEquals(listOf("windows", "linux"), loaded.platforms)
        assertNotNull(loaded.systemRequirements)
        assertEquals(2, loaded.systemRequirements?.size)
        assertEquals("16 GB RAM", loaded.systemRequirements?.get(1)?.specValue)
        assertEquals("Steam", loaded.otherStores?.first()?.storeName)
    }

    @Test
    fun `native SQL clearCategoriesFromAllGames and deleteOrphanedGames preserve wishlisted games`() {
        gameRepository.saveAll(
            listOf(
                game("orphan-game", DealCategory.HOT_DEALS),
                game("wishlisted-game", DealCategory.HOT_DEALS)
            )
        )
        val user = userRepository.save(User(email = "collector@treasure.dev", providerId = "google-sub-1"))
        wishlistItemRepository.save(WishlistItem(user = user, gameId = "wishlisted-game"))

        gameRepository.clearCategoriesFromAllGames(listOf(DealCategory.HOT_DEALS.name))
        gameRepository.deleteOrphanedGames()

        assertFalse(gameRepository.findById("orphan-game").isPresent)
        assertTrue(gameRepository.findById("wishlisted-game").isPresent)
    }
}
