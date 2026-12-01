package com.treasure.treasurebackend.unit

import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.util.DealCategory
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class EntityEqualityTest {

    @Test
    fun `transient User instances with id 0 are not equal to each other`() {
        val userA = User(id = 0L, email = "a@treasure.dev")
        val userB = User(id = 0L, email = "a@treasure.dev")

        assertNotEquals(userA, userB)
        assertEquals(userA, userA)
    }

    @Test
    fun `persisted User instances with identical non-zero id are equal and share stable hashCode`() {
        val user1 = User(id = 10L, email = "one@treasure.dev")
        val user2 = User(id = 10L, email = "updated@treasure.dev")
        val user3 = User(id = 11L, email = "one@treasure.dev")

        assertEquals(user1, user2)
        assertEquals(user1.hashCode(), user2.hashCode())
        assertNotEquals(user1, user3)
    }

    @Test
    fun `GameEntity equality compares by id only`() {
        val game1 = GameEntity(
            id = "game-1",
            title = "Hades",
            thumbnail = null,
            primaryStore = "Steam",
            originalPrice = 20.0,
            currentPrice = 10.0,
            discountPercent = 50,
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
            otherStores = null,
            categories = mutableSetOf(DealCategory.HOT_DEALS)
        )
        val game1Copy = game1.copy(currentPrice = 5.0, discountPercent = 75)
        val game2 = game1.copy(id = "game-2")

        assertEquals(game1, game1Copy)
        assertEquals(game1.hashCode(), game1Copy.hashCode())
        assertNotEquals(game1, game2)
    }
}
