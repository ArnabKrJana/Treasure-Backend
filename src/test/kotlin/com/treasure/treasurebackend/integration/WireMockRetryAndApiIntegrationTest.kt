package com.treasure.treasurebackend.integration

import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.equalTo
import com.github.tomakehurst.wiremock.client.WireMock.get
import com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.post
import com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo
import com.github.tomakehurst.wiremock.stubbing.Scenario
import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.repository.GameRepository
import com.treasure.treasurebackend.service.GameService
import com.treasure.treasurebackend.util.Constants
import com.treasure.treasurebackend.util.DealCategory
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.redis.core.StringRedisTemplate
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WireMockRetryAndApiIntegrationTest : BaseIntegrationTest() {

    @Autowired
    private lateinit var gameService: GameService

    @Autowired
    private lateinit var gameRepository: GameRepository

    @Autowired
    private lateinit var redisTemplate: StringRedisTemplate

    @BeforeEach
    fun resetState() {
        wireMock.resetAll()
        gameRepository.deleteAll()
        redisTemplate.delete(listOf(Constants.REDIS_TWITCH_TOKEN_KEY, "igdb:anticipated:total_count"))
    }

    @Test
    fun `Coroutine retry recovers after two 503 responses from ITAD and persists deal to Postgres`(): Unit = runBlocking {
        wireMock.stubFor(
            get(urlPathEqualTo("/deals/v2"))
                .inScenario("itad-retry")
                .whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse().withStatus(503))
                .willSetStateTo("attempt-2")
        )
        wireMock.stubFor(
            get(urlPathEqualTo("/deals/v2"))
                .inScenario("itad-retry")
                .whenScenarioStateIs("attempt-2")
                .willReturn(aResponse().withStatus(503))
                .willSetStateTo("attempt-3")
        )
        wireMock.stubFor(
            get(urlPathEqualTo("/deals/v2"))
                .inScenario("itad-retry")
                .whenScenarioStateIs("attempt-3")
                .willReturn(
                    aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(
                            """
                            {
                              "nextOffset": 1,
                              "hasMore": false,
                              "list": [
                                {
                                  "id": "itad-retry-1",
                                  "title": "Dead Cells",
                                  "slug": "dead-cells",
                                  "type": "game",
                                  "assets": { "banner400": "https://cdn/dc.jpg", "boxart": null },
                                  "deal": {
                                    "shop": { "id": 61, "name": "Steam" },
                                    "price": { "amount": 299.0 },
                                    "regular": { "amount": 599.0 },
                                    "cut": 50,
                                    "url": "https://store.steampowered.com/app/588650",
                                    "platforms": [{ "id": 1, "name": "windows" }]
                                  }
                                }
                              ]
                            }
                            """.trimIndent()
                        )
                )
        )

        val page = gameService.getItadDealsPaged("HOT_DEALS", page = 0, size = 1)

        assertEquals(1, page.content.size)
        assertEquals("Dead Cells", page.content.first().title)
        assertTrue(gameRepository.findById("itad-retry-1").isPresent)

        // Proves @Retryable made 3 calls and ItadAuthInterceptor normalized shops + appended API key
        wireMock.verify(
            3,
            getRequestedFor(urlPathEqualTo("/deals/v2"))
                .withQueryParam("key", equalTo("test-itad-api-key"))
                .withQueryParam("shops", equalTo("61,35,16"))
        )
    }

    @Test
    fun `getEnrichedGameDetails orchestrates ITAD and Steam via WireMock and persists JSONB`(): Unit = runBlocking {
        gameRepository.save(
            GameEntity(
                id = "itad-hades",
                title = "Hades",
                thumbnail = null,
                primaryStore = "Steam",
                originalPrice = 500.0,
                currentPrice = 250.0,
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
                platforms = listOf("windows"),
                systemRequirements = null,
                otherStores = null,
                categories = mutableSetOf(DealCategory.HOT_DEALS)
            )
        )

        wireMock.stubFor(
            get(urlPathEqualTo("/games/info/v2"))
                .willReturn(
                    aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""{"id":"itad-hades","title":"Hades","appid":1145360,"assets":null,"developers":[],"publishers":[]}""")
                )
        )
        wireMock.stubFor(
            post(urlPathEqualTo("/games/overview/v2"))
                .willReturn(
                    aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(
                            """
                            {
                              "prices": [
                                {
                                  "id": "itad-hades",
                                  "current": {
                                    "shop": { "id": 61, "name": "Steam" },
                                    "price": { "amount": 200.0 },
                                    "regular": { "amount": 500.0 },
                                    "cut": 60,
                                    "url": "https://store.steampowered.com/app/1145360",
                                    "timestamp": null
                                  },
                                  "lowest": null
                                }
                              ]
                            }
                            """.trimIndent()
                        )
                )
        )
        wireMock.stubFor(
            get(urlPathEqualTo("/appdetails"))
                .withQueryParam("appids", equalTo("1145360"))
                .willReturn(
                    aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(
                            """
                            {
                              "1145360": {
                                "success": true,
                                "data": {
                                  "name": "Hades",
                                  "detailed_description": "<p>Full</p>",
                                  "short_description": "Battle out of hell",
                                  "required_age": "12",
                                  "developers": ["Supergiant Games"],
                                  "publishers": ["Supergiant Games"],
                                  "header_image": "https://cdn/header.jpg",
                                  "screenshots": [{ "path_thumbnail": "t1", "path_full": "https://cdn/full.jpg" }],
                                  "movies": [],
                                  "pc_requirements": {
                                    "minimum": "<strong>OS:</strong> Windows 10",
                                    "recommended": "<strong>Memory:</strong> 16 GB RAM"
                                  },
                                  "mac_requirements": [],
                                  "linux_requirements": [],
                                  "release_date": { "date": "17 Sep, 2020" },
                                  "platforms": { "windows": true, "mac": true, "linux": false },
                                  "genres": [{ "description": "Action" }]
                                }
                              }
                            }
                            """.trimIndent()
                        )
                )
        )

        gameService.getEnrichedGameDetails("itad-hades")

        val persisted = gameRepository.findById("itad-hades").orElseThrow()
        assertEquals("Battle out of hell", persisted.description)
        assertEquals("Supergiant Games", persisted.developer)
        assertEquals(200.0, persisted.currentPrice)
        assertEquals(2, persisted.systemRequirements?.size)
        assertEquals("16 GB RAM", persisted.systemRequirements?.get(1)?.specValue)
        assertNotNull(persisted.lastEnrichedAt)
    }

    @Test
    fun `IGDB pipeline fetches Twitch token, injects auth headers, and caches in Redis`(): Unit = runBlocking {
        wireMock.stubFor(
            post(urlPathEqualTo("/token"))
                .willReturn(
                    aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""{"access_token":"tw-secret-token","expires_in":7200,"token_type":"bearer"}""")
                )
        )
        wireMock.stubFor(
            post(urlPathEqualTo("/games"))
                .willReturn(
                    aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(
                            """
                            [
                              {
                                "id": "55",
                                "name": "Hades II",
                                "summary": "Sequel",
                                "first_release_date": 1800000000,
                                "hypes": 500,
                                "cover": { "image_id": "co999" },
                                "artworks": [],
                                "genres": [{ "name": "Roguelike" }],
                                "platforms": [{ "name": "PC" }],
                                "external_games": [{ "uid": "1145350", "category": 1 }]
                              }
                            ]
                            """.trimIndent()
                        )
                )
        )
        wireMock.stubFor(
            post(urlPathEqualTo("/games/count"))
                .willReturn(
                    aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("""{"count": 15}""")
                )
        )

        val page = gameService.getIgdbAnticipatedPaged(0, 10)

        assertEquals(15L, page.totalElements)
        assertEquals("1145350", page.content.first().id)
        assertEquals("tw-secret-token", redisTemplate.opsForValue().get(Constants.REDIS_TWITCH_TOKEN_KEY))
        assertEquals("15", redisTemplate.opsForValue().get("igdb:anticipated:total_count"))

        wireMock.verify(
            postRequestedFor(urlPathEqualTo("/games"))
                .withHeader(Constants.HEADER_CLIENT_ID, equalTo("test-twitch-client-id"))
                .withHeader(Constants.HEADER_AUTHORIZATION, equalTo("Bearer tw-secret-token"))
        )
    }
}
