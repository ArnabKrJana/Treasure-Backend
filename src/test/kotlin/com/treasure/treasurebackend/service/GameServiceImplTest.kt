package com.treasure.treasurebackend.service

import com.treasure.treasurebackend.client.IgdbApiClient
import com.treasure.treasurebackend.client.ItadApiClient
import com.treasure.treasurebackend.client.SteamApiClient
import com.treasure.treasurebackend.dto.IgdbCountDto
import com.treasure.treasurebackend.dto.IgdbExternalGame
import com.treasure.treasurebackend.dto.IgdbGameDto
import com.treasure.treasurebackend.dto.SteamAppResponse
import com.treasure.treasurebackend.dto.SteamGameDataDto
import com.treasure.treasurebackend.dto.SteamGenreDto
import com.treasure.treasurebackend.dto.SteamMovieDto
import com.treasure.treasurebackend.dto.SteamMovieSourceDto
import com.treasure.treasurebackend.dto.SteamReleaseDateDto
import com.treasure.treasurebackend.dto.SteamRequirementsDto
import com.treasure.treasurebackend.dto.SteamScreenshotDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadDealDetailDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadDealItemDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadGameInfoDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadOverviewDealDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadOverviewPriceDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadOverviewResponseDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadPlatformDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadPriceDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadResponseDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadShopDto
import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.repository.GameRepository
import com.treasure.treasurebackend.service.impl.GameServiceImpl
import com.treasure.treasurebackend.util.DealCategory
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.ValueOperations
import java.time.Duration
import java.time.Instant
import java.util.Optional
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameServiceImplTest {

    private val itadClient: ItadApiClient = mockk()
    private val igdbClient: IgdbApiClient = mockk()
    private val steamClient: SteamApiClient = mockk()
    private val gameRepository: GameRepository = mockk()
    private val redisTemplate: StringRedisTemplate = mockk()
    private val valueOps: ValueOperations<String, String> = mockk(relaxed = true)

    private lateinit var service: GameServiceImpl

    private fun game(
        id: String,
        title: String = "Game $id",
        categories: MutableSet<DealCategory> = mutableSetOf(DealCategory.HOT_DEALS),
        lastEnrichedAt: Instant? = null,
        description: String? = null
    ) = GameEntity(
        id = id,
        title = title,
        thumbnail = "https://img/$id.jpg",
        primaryStore = "Steam",
        originalPrice = 100.0,
        currentPrice = 50.0,
        discountPercent = 50,
        upVotes = null,
        upVoteColor = null,
        expectedReleaseDate = null,
        hypeScore = null,
        description = description,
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
        categories = categories,
        lastEnrichedAt = lastEnrichedAt
    )

    private fun dealDto(id: String, platforms: List<ItadPlatformDto> = listOf(ItadPlatformDto(1, "windows"))) =
        ItadDealItemDto(
            id = id,
            title = "Title $id",
            slug = "title-$id",
            type = "game",
            assets = null,
            deal = ItadDealDetailDto(
                shop = ItadShopDto(61, "Steam"),
                price = ItadPriceDto(50.0),
                regular = ItadPriceDto(100.0),
                cut = 50,
                url = "https://store.example/$id",
                platforms = platforms
            )
        )

    @BeforeEach
    fun setUp() {
        every { redisTemplate.opsForValue() } returns valueOps
        service = GameServiceImpl(
            itadClient = itadClient,
            igdbClient = igdbClient,
            steamClient = steamClient,
            gameRepository = gameRepository,
            redisTemplate = redisTemplate
        )
    }

    @Test
    fun `getItadDealsPaged returns cached DB page without calling ITAD when full page exists`() = runTest {
        val cached = listOf(game("g1"), game("g2"))
        every { gameRepository.findByCategoriesContaining(DealCategory.HOT_DEALS, any()) } returns PageImpl(cached)

        val page = service.getItadDealsPaged("HOT_DEALS", page = 0, size = 2)

        assertEquals(2, page.content.size)
        assertEquals(3L, page.totalElements) // fakeTotalCount = (0 + 1) * 2 + 1
        verify(exactly = 0) { itadClient.getDeals(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `getItadDealsPaged queries ITAD with -cut for LOWEST_PRICE on cache miss`() = runTest {
        every { gameRepository.findByCategoriesContaining(DealCategory.LOWEST_PRICE, any()) } returns PageImpl(emptyList())
        every {
            itadClient.getDeals("IN", "-cut", "61,35,16", 2, 0)
        } returns ItadResponseDto(nextOffset = null, hasMore = false, list = listOf(dealDto("d1")))
        every { gameRepository.findAllById(listOf("d1")) } returns emptyList()
        every { gameRepository.saveAll(any<List<GameEntity>>()) } answers { firstArg() }

        val page = service.getItadDealsPaged("LOWEST_PRICE", page = 0, size = 2)

        assertEquals(1, page.content.size)
        assertEquals(1L, page.totalElements)
    }

    @Test
    fun `getPlatformSpecificDealsPaged over-fetches 4x and filters by Mac platform ID 2`() = runTest {
        every { gameRepository.findByCategoriesContaining(DealCategory.MAC_COMPATIBLE, any()) } returns PageImpl(emptyList())
        val dtos = listOf(
            dealDto("win-only", listOf(ItadPlatformDto(1, "windows"))),
            dealDto("mac-1", listOf(ItadPlatformDto(1, "windows"), ItadPlatformDto(2, "mac"))),
            dealDto("mac-2", listOf(ItadPlatformDto(2, "mac"))),
            dealDto("mac-3", listOf(ItadPlatformDto(2, "mac")))
        )
        every { itadClient.getDeals("IN", "-hot", "61,35,16", 8, 0) } returns
            ItadResponseDto(nextOffset = 8, hasMore = true, list = dtos)
        every { gameRepository.findAllById(any()) } returns emptyList()
        every { gameRepository.saveAll(any<List<GameEntity>>()) } answers { firstArg() }

        val page = service.getPlatformSpecificDealsPaged(page = 0, size = 2, platformId = 2)

        assertEquals(listOf("mac-1", "mac-2"), page.content.map { it.id })
        assertEquals(3L, page.totalElements) // hasMore = true -> (0 + 1) * 2 + 1
    }

    @Test
    fun `getIgdbAnticipatedPaged uses cached Redis count and avoids second count query`() = runTest {
        every { gameRepository.findByCategoriesContaining(DealCategory.MOST_ANTICIPATED, any()) } returns PageImpl(emptyList())
        every { valueOps.get("igdb:anticipated:total_count") } returns "250"
        every { igdbClient.fetchGames(any()) } returns listOf(
            IgdbGameDto(
                id = "10",
                name = "GTA VI",
                summary = "Upcoming",
                firstReleaseDate = 1800000000L,
                hypes = 900,
                cover = null,
                artworks = null,
                genres = null,
                platforms = null,
                externalGames = listOf(IgdbExternalGame("555", category = 1))
            )
        )
        every { gameRepository.findAllById(listOf("555")) } returns emptyList()
        every { gameRepository.saveAll(any<List<GameEntity>>()) } answers { firstArg() }

        val page = service.getIgdbAnticipatedPaged(page = 0, size = 10)

        assertEquals(250L, page.totalElements)
        assertEquals("555", page.content.first().id)
        verify(exactly = 0) { igdbClient.fetchGamesCount(any()) }
    }

    @Test
    fun `getIgdbAnticipatedPaged caches IGDB count in Redis for 12 hours on cache miss`() = runTest {
        every { gameRepository.findByCategoriesContaining(DealCategory.MOST_ANTICIPATED, any()) } returns PageImpl(emptyList())
        every { valueOps.get("igdb:anticipated:total_count") } returns null
        every { igdbClient.fetchGames(any()) } returns emptyList()
        every { igdbClient.fetchGamesCount(any()) } returns IgdbCountDto(count = 42L)

        val page = service.getIgdbAnticipatedPaged(page = 0, size = 10)

        assertEquals(42L, page.totalElements)
        verify(exactly = 1) {
            valueOps.set("igdb:anticipated:total_count", "42", Duration.ofHours(12))
        }
    }

    @Test
    fun `searchGames returns emptyList gracefully when ITAD client throws`() = runTest {
        every { itadClient.searchGames("witcher") } throws RuntimeException("Timeout")

        val results = service.searchGames("witcher")

        assertTrue(results.isEmpty())
    }

    @Test
    fun `mergeAndSaveGames deduplicates IDs and preserves enriched fields and existing categories`() = runTest {
        val enrichedTimestamp = Instant.parse("2026-01-01T00:00:00Z")
        val existing = game(
            id = "g1",
            categories = mutableSetOf(DealCategory.LOWEST_PRICE),
            lastEnrichedAt = enrichedTimestamp,
            description = "Rich Steam description"
        ).apply {
            developer = "Supergiant"
            screenshots = listOf("https://cdn/s1.jpg")
        }

        val incomingDuplicate1 = game(id = "g1", categories = mutableSetOf(DealCategory.HOT_DEALS), description = null)
        val incomingDuplicate2 = game(id = "g1", categories = mutableSetOf(DealCategory.HOT_DEALS), description = null)
        val savedSlot = slot<List<GameEntity>>()

        every { gameRepository.findAllById(listOf("g1")) } returns listOf(existing)
        every { gameRepository.saveAll(capture(savedSlot)) } answers { firstArg() }

        service.mergeAndSaveGames(listOf(incomingDuplicate1, incomingDuplicate2))

        assertEquals(1, savedSlot.captured.size)
        val merged = savedSlot.captured.first()
        assertEquals("Rich Steam description", merged.description)
        assertEquals("Supergiant", merged.developer)
        assertEquals(listOf("https://cdn/s1.jpg"), merged.screenshots)
        assertEquals(enrichedTimestamp, merged.lastEnrichedAt)
        assertEquals(setOf(DealCategory.HOT_DEALS, DealCategory.LOWEST_PRICE), merged.categories)
    }

    @Test
    fun `getEnrichedGameDetails returns cached game immediately when already enriched`() = runTest {
        val alreadyEnriched = game(
            id = "g1",
            lastEnrichedAt = Instant.now(),
            description = "Cached description"
        )
        every { gameRepository.findById("g1") } returns Optional.of(alreadyEnriched)

        val result = service.getEnrichedGameDetails("g1")

        assertEquals(alreadyEnriched, result)
        verify(exactly = 0) { itadClient.getInfo(any(), any()) }
        verify(exactly = 0) { steamClient.getExtraData(any(), any()) }
    }

    @Test
    fun `getEnrichedGameDetails throws when gameId does not exist`() = runTest {
        every { gameRepository.findById("missing") } returns Optional.empty()

        assertFailsWith<RuntimeException> {
            service.getEnrichedGameDetails("missing")
        }
    }

    @Test
    fun `getEnrichedGameDetails aggregates ITAD overview and Steam metadata with parsed specs`() = runTest {
        val baseGame = game("itad-1", categories = mutableSetOf(DealCategory.HOT_DEALS))
        every { gameRepository.findById("itad-1") } returns Optional.of(baseGame)
        every { itadClient.getInfo("IN", "itad-1") } returns ItadGameInfoDto(
            id = "itad-1",
            title = "Hades",
            steamAppId = 1145360,
            assets = null,
            developers = null,
            publishers = null
        )
        every { steamClient.getExtraData("1145360", any()) } returns mapOf(
            "1145360" to SteamAppResponse(
                success = true,
                data = SteamGameDataDto(
                    name = "Hades",
                    descriptionHtml = "<p>Defy the god of the dead</p>",
                    shortDescription = "Rogue-like &amp; action",
                    requiredAge = "12",
                    developers = listOf("Supergiant Games"),
                    publishers = listOf("Supergiant Games"),
                    headerImage = null,
                    screenshots = listOf(SteamScreenshotDto("thumb", "https://steam/full1.jpg")),
                    movies = listOf(
                        SteamMovieDto(
                            name = "Trailer",
                            highlight = true,
                            mp4 = SteamMovieSourceDto("https://sd.mp4", "https://hd.mp4"),
                            webm = null,
                            hlsUrl = "https://stream.m3u8",
                            dashUrl = "https://stream.mpd"
                        )
                    ),
                    pcRequirements = SteamRequirementsDto(
                        minimum = "<strong>OS:</strong> Windows 7<br><strong>Memory:</strong> 4 GB RAM",
                        recommended = "<strong>Memory:</strong> 8 GB RAM"
                    ),
                    macRequirements = null,
                    linuxRequirements = null,
                    releaseDate = SteamReleaseDateDto("17 Sep, 2020"),
                    platforms = null,
                    genres = listOf(SteamGenreDto("Action"), SteamGenreDto("Indie"))
                )
            )
        )
        every { itadClient.getPriceOverview("IN", "61,35,16", listOf("itad-1")) } returns ItadOverviewResponseDto(
            prices = listOf(
                ItadOverviewPriceDto(
                    id = "itad-1",
                    current = ItadOverviewDealDto(
                        shop = ItadShopDto(61, "Steam"),
                        price = ItadPriceDto(250.0),
                        regular = ItadPriceDto(500.0),
                        cut = 50,
                        url = "https://store.steampowered.com/app/1145360",
                        timestamp = null
                    ),
                    lowest = null
                )
            )
        )
        every { gameRepository.save(any()) } answers { firstArg() }

        val enriched = service.getEnrichedGameDetails("itad-1")

        assertEquals("Rogue-like & action", enriched.description)
        assertEquals("Supergiant Games", enriched.developer)
        assertEquals("https://stream.m3u8", enriched.trailerUrl)
        assertEquals(listOf("https://steam/full1.jpg"), enriched.screenshots)
        assertEquals(listOf("Action", "Indie"), enriched.genres)
        assertEquals(250.0, enriched.currentPrice)
        assertEquals(1, enriched.otherStores?.size)
        assertNotNull(enriched.lastEnrichedAt)

        val specs = assertNotNull(enriched.systemRequirements)
        assertEquals(3, specs.size)
        assertEquals("OS", specs[0].specName)
        assertEquals("Windows 7", specs[0].specValue)
        assertEquals("Minimum", specs[0].type)
        assertEquals("Maximum", specs[2].type)
    }

    @Test
    fun `cleanSteamHtml strips HTML tags, decodes entities, and preserves null or blank`() {
        assertNull(service.cleanSteamHtml(null))
        assertEquals("   ", service.cleanSteamHtml("   "))
        assertEquals(
            """Play "Hades" <now> & win!""",
            service.cleanSteamHtml("""<b>Play</b> &quot;Hades&quot; &lt;now&gt; &amp; win! """)
        )
    }
}
