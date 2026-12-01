package com.treasure.treasurebackend.service.impl

import com.treasure.treasurebackend.client.IgdbApiClient
import com.treasure.treasurebackend.client.ItadApiClient
import com.treasure.treasurebackend.client.SteamApiClient
import com.treasure.treasurebackend.dto.SteamGameDataDto
import com.treasure.treasurebackend.dto.itadResponseDto.ItadOverviewPriceDto
import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.entity.StoreDeal
import com.treasure.treasurebackend.entity.SystemRequirement
import com.treasure.treasurebackend.repository.GameRepository
import com.treasure.treasurebackend.service.GameService
import com.treasure.treasurebackend.util.DealCategory
import com.treasure.treasurebackend.util.RequirementType
import com.treasure.treasurebackend.util.retryTransient
import com.treasure.treasurebackend.util.toEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClientException
import java.net.SocketException
import java.time.Duration
import java.time.Instant

/**
 * Concrete implementation of [GameService] orchestrating multi-provider game data ingestion,
 * parallel enrichment, deal pagination, and mutex-protected database merging.
 *
 * Employs non-blocking coroutine retry ([retryTransient]) on transient network and database
 * integrity exceptions with exponential backoff to ensure reliable API synchronization.
 *
 * @property itadClient REST client for IsThereAnyDeal pricing, search, and store deal endpoints.
 * @property igdbClient REST client for Twitch/IGDB game catalog and hype metrics.
 * @property steamClient REST client for Steam Storefront application details and hardware specifications.
 * @property gameRepository JPA repository for video game entity persistence.
 * @property redisTemplate Template for caching volatile metrics (e.g. anticipated total counts).
 */
@Service
class GameServiceImpl(
    private val itadClient: ItadApiClient,
    private val igdbClient: IgdbApiClient,
    private val steamClient: SteamApiClient,
    private val gameRepository: GameRepository,
    private val redisTemplate: StringRedisTemplate,
    @Value("\${app.retry.initial-delay-ms:2000}") private val retryInitialDelayMs: Long = 2000L
) : GameService {
    private val logger = LoggerFactory.getLogger(javaClass)

    private val saveMutex = Mutex()

    private fun isTransientExternalError(error: Throwable): Boolean =
        error is RestClientException ||
            error is SocketException ||
            error is DataIntegrityViolationException

    /**
     * Retrieves paginated game deals from ITAD for a specific deal category (e.g., `HOT_DEALS`).
     *
     * Checks the local database first; if a full page is cached, returns it. Otherwise, calls the
     * ITAD deals API, converts the deals to entities, merges with existing database records, and returns.
     *
     * @param category Target deal category name.
     * @param page Zero-based page index.
     * @param size Number of records per page.
     * @return Paginated [Page] of [GameEntity] instances.
     */
    override suspend fun getItadDealsPaged(category: String, page: Int, size: Int): Page<GameEntity> =
        retryTransient(
            maxAttempts = 3,
            initialDelayMs = retryInitialDelayMs,
            multiplier = 2.0,
            shouldRetry = ::isTransientExternalError
        ) {
            val targetCategory = DealCategory.valueOf(category)

            val pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "discountPercent"))
            val cachedPage = gameRepository.findByCategoriesContaining(targetCategory, pageRequest)

            if (cachedPage.content.size == size) {
                val fakeTotalCount = ((page + 1) * size + 1).toLong()
                return@retryTransient PageImpl(cachedPage.content, pageRequest, fakeTotalCount)
            }

            val offset = page * size
            val sortParam = if (targetCategory == DealCategory.HOT_DEALS) "-hot" else "-cut"

            val response = itadClient.getDeals("IN", sortParam, "61,35,16", size, offset)

            val fetchedEntities = response.list.map { it.toEntity(targetCategory) }
            val savedEntities = mergeAndSaveGames(fetchedEntities)

            val totalCount = if (response.hasMore) {
                ((page + 1) * size + 1).toLong()
            } else {
                (page * size + response.list.size).toLong()
            }

            PageImpl(savedEntities, pageRequest, totalCount)
        }

    /**
     * Retrieves paginated deals filtered in-memory for a specific operating system platform ID.
     *
     * Over-fetches a larger batch (4x size) from ITAD to account for platform filtering,
     * extracts matches, saves them under `MAC_COMPATIBLE` or `LINUX_COMPATIBLE`, and returns the page.
     *
     * @param page Zero-based page index.
     * @param size Number of records to return.
     * @param platformId Operating system identifier (2 = Mac, 3 = Linux).
     * @return Paginated [Page] of platform-compatible [GameEntity] items.
     */
    override suspend fun getPlatformSpecificDealsPaged(page: Int, size: Int, platformId: Int): Page<GameEntity> =
        retryTransient(
            maxAttempts = 3,
            initialDelayMs = retryInitialDelayMs,
            multiplier = 2.0,
            shouldRetry = ::isTransientExternalError
        ) {
            val targetCategory = if (platformId == 2) DealCategory.MAC_COMPATIBLE else DealCategory.LINUX_COMPATIBLE

            val pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "discountPercent"))
            val cachedPage = gameRepository.findByCategoriesContaining(targetCategory, pageRequest)

            if (cachedPage.content.size == size) {
                val fakeTotalCount = ((page + 1) * size + 1).toLong()
                return@retryTransient PageImpl(cachedPage.content, pageRequest, fakeTotalCount)
            }

            val overFetchSize = size * 4
            val offset = page * overFetchSize

            val response = itadClient.getDeals("IN", "-hot", "61,35,16", overFetchSize, offset)

            val filteredDeals = response.list.filter { deal ->
                deal.deal.platforms?.any { it.id == platformId } == true
            }.take(size)

            val fetchedEntities = filteredDeals.map { it.toEntity(targetCategory) }
            val savedEntities = mergeAndSaveGames(fetchedEntities)

            val totalCount = if (response.hasMore) {
                ((page + 1) * size + 1).toLong()
            } else {
                (page * size + filteredDeals.size).toLong()
            }

            PageImpl(savedEntities, pageRequest, totalCount)
        }

    /**
     * Retrieves upcoming games from IGDB sorted by anticipation and hype score.
     *
     * Constructs IGDB Apicalypse queries, caches total counts in Redis for 12 hours,
     * and maps results to [GameEntity] records under [DealCategory.MOST_ANTICIPATED].
     *
     * @param page Zero-based page index.
     * @param size Number of items per page.
     * @return Paginated [Page] of anticipated [GameEntity] records.
     */
    override suspend fun getIgdbAnticipatedPaged(page: Int, size: Int): Page<GameEntity> =
        retryTransient(
            maxAttempts = 3,
            initialDelayMs = retryInitialDelayMs,
            multiplier = 2.0,
            shouldRetry = ::isTransientExternalError
        ) {
            coroutineScope {
                val pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "expectedReleaseDate"))

                val cachedPage = gameRepository.findByCategoriesContaining(DealCategory.MOST_ANTICIPATED, pageRequest)
                if (cachedPage.content.size == size) {
                    val fakeTotalCount = ((page + 1) * size + 1).toLong()
                    return@coroutineScope PageImpl(cachedPage.content, pageRequest, fakeTotalCount)
                }

                val offset = page * size
                val currentUnixTime = System.currentTimeMillis() / 1000

                val dataQuery = """
                    fields name, cover.image_id, artworks.image_id, first_release_date, hypes, summary, genres.name, platforms.name, external_games.uid, external_games.category;
                    where first_release_date > $currentUnixTime & game_type = 0 & platforms = (6);
                    sort hypes desc;
                    limit $size;
                    offset $offset;
                """.trimIndent()

                val countQuery = """
                    where first_release_date > $currentUnixTime & game_type = 0 & platforms = (6);
                """.trimIndent()

                val redisCountKey = "igdb:anticipated:total_count"
                val cachedCountStr = redisTemplate.opsForValue().get(redisCountKey)

                val gamesJob = async(Dispatchers.IO) { igdbClient.fetchGames(dataQuery) }
                val countJob = if (cachedCountStr == null) {
                    async(Dispatchers.IO) { igdbClient.fetchGamesCount(countQuery) }
                } else null

                val igdbGames = gamesJob.await()

                val totalCount: Long = if (cachedCountStr != null) {
                    cachedCountStr.toLong()
                } else {
                    val freshCount = countJob?.await()?.count ?: 0L
                    redisTemplate.opsForValue().set(redisCountKey, freshCount.toString(), Duration.ofHours(12))
                    freshCount
                }

                val fetchedEntities = igdbGames.map { it.toEntity(DealCategory.MOST_ANTICIPATED) }
                val savedEntities = mergeAndSaveGames(fetchedEntities)

                PageImpl(savedEntities, pageRequest, totalCount)
            }
        }

    /**
     * Searches games by title or keyword query against ITAD.
     *
     * Converts search results into lightweight [GameEntity] records and persists them.
     *
     * @param query Search query string.
     * @return List of matching [GameEntity] items, or empty list if no results or on error.
     */
    override suspend fun searchGames(query: String): List<GameEntity> {
        try {
            val results = itadClient.searchGames(query)

            if (results.isEmpty()) {
                return emptyList()
            }

            val fetchedEntities = results.map { it.toEntity() }
            return mergeAndSaveGames(fetchedEntities)

        } catch (e: Exception) {
            logger.error("Error searching games for query: $query", e)
            return emptyList()
        }
    }

    /**
     * Master Orchestrator:
     * Concurrently queries ITAD price overview and Steam Storefront API to enrich game details.
     *
     * Checks if previously enriched; if not, fetches Steam descriptions, developers, publishers,
     * screenshots, trailers, system requirements, and alternative store prices in parallel.
     *
     * @param gameId The game's unique identifier.
     * @return Fully enriched and persisted [GameEntity].
     * @throws RuntimeException If the game is not found in the database.
     */
    override suspend fun getEnrichedGameDetails(gameId: String): GameEntity = coroutineScope {
        val game = gameRepository.findById(gameId)
            .orElseThrow { RuntimeException("Game ID $gameId not found in database") }

        if (game.lastEnrichedAt != null && !game.description.isNullOrBlank()) {
            return@coroutineScope game
        }

        val isAnticipated = game.categories.contains(DealCategory.MOST_ANTICIPATED)

        var steamResponse: SteamGameDataDto? = null
        var overviewResponse: ItadOverviewPriceDto? = null

        if (isAnticipated) {
            try {
                val response = steamClient.getExtraData(game.id)
                steamResponse = response[game.id]?.data
            } catch (e: Exception) {
                logger.error("Failed to fetch Anticipated Steam Data for ID: ${game.id}", e)
            }
        } else {
            val infoResponse = itadClient.getInfo("IN", gameId)
            val steamAppId = infoResponse.steamAppId?.toString()

            val steamJob = async(Dispatchers.IO) {
                if (steamAppId != null) {
                    try {
                        steamClient.getExtraData(steamAppId)
                    } catch (e: Exception) {
                        logger.error("Steam API Request failed for App ID: $steamAppId", e)
                        null
                    }
                } else {
                    logger.warn("ITAD returned a null Steam App ID for Game ID: $gameId")
                    null
                }
            }

            val itadOverviewJob = async(Dispatchers.IO) {
                try {
                    itadClient.getPriceOverview("IN", "61,35,16", listOf(gameId))
                } catch (e: Exception) {
                    logger.error("ITAD Overview Request failed for Game ID: $gameId", e)
                    null
                }
            }

            steamResponse = steamJob.await()?.get(steamAppId)?.data
            overviewResponse = itadOverviewJob.await()?.prices?.firstOrNull { it.id == gameId }
        }

        val reqs = parseRequirements(
            steamResponse?.pcRequirements?.minimum,
            steamResponse?.pcRequirements?.recommended
        )

        val deals = mutableListOf<StoreDeal>()
        overviewResponse?.current?.let { deal ->
            deals.add(StoreDeal(deal.shop.name, deal.url ?: "", deal.regular.amount, deal.price.amount))
        }

        val firstMovie = steamResponse?.movies?.firstOrNull()

        val enrichedGame = game.copy(
            description = steamResponse?.shortDescription?.let { cleanSteamHtml(it) } ?: game.description,
            developer = steamResponse?.developers?.firstOrNull() ?: game.developer,
            publisher = steamResponse?.publishers?.firstOrNull() ?: game.publisher,
            franchise = null,
            releaseDate = steamResponse?.releaseDate?.date ?: game.releaseDate,
            maturityRating = steamResponse?.requiredAge?.toString() ?: game.maturityRating,
            trailerUrl =
                firstMovie?.hlsUrl
                    ?: firstMovie?.dashUrl
                    ?: firstMovie?.mp4?.hd
                    ?: firstMovie?.mp4?.sd
                    ?: firstMovie?.webm?.hd
                    ?: firstMovie?.webm?.sd,
            screenshots = steamResponse?.screenshots?.mapNotNull { it.full } ?: game.screenshots,
            genres = steamResponse?.genres?.mapNotNull { it.description } ?: game.genres,
            systemRequirements = reqs.ifEmpty { game.systemRequirements },
            otherStores = deals.ifEmpty { game.otherStores },
            currentPrice = overviewResponse?.current?.price?.amount ?: game.currentPrice,
            originalPrice = overviewResponse?.current?.regular?.amount ?: game.originalPrice,
            discountPercent = overviewResponse?.current?.cut ?: game.discountPercent,
            primaryStore = overviewResponse?.current?.shop?.name ?: game.primaryStore,

            lastEnrichedAt = if (steamResponse != null) Instant.now() else game.lastEnrichedAt
        )

        return@coroutineScope gameRepository.save(enrichedGame)
    }

    /**
     * Merges freshly fetched game records into the PostgreSQL database under a mutex lock.
     *
     * Prevents race conditions during simultaneous batch writes and preserves already-enriched
     * fields (e.g. descriptions, screenshots, system specs) on existing game rows.
     *
     * @param fetchedGames List of [GameEntity] items to merge.
     * @return List of persisted [GameEntity] items.
     */
    override suspend fun mergeAndSaveGames(fetchedGames: List<GameEntity>): List<GameEntity> {
        if (fetchedGames.isEmpty()) return emptyList()

        val uniqueEntities = fetchedGames.distinctBy { it.id }

        return saveMutex.withLock {
            val gameIds = uniqueEntities.map { it.id }

            val existingGames = gameRepository.findAllById(gameIds).associateBy { it.id }

            val gamesToSave = uniqueEntities.map { newGame ->
                val existingGame = existingGames[newGame.id]
                if (existingGame != null) {
                    newGame.categories.addAll(existingGame.categories)

                    if (existingGame.lastEnrichedAt != null) {
                        newGame.description = existingGame.description ?: newGame.description
                        newGame.developer = existingGame.developer ?: newGame.developer
                        newGame.publisher = existingGame.publisher ?: newGame.publisher
                        newGame.franchise = existingGame.franchise ?: newGame.franchise
                        newGame.releaseDate = existingGame.releaseDate ?: newGame.releaseDate
                        newGame.maturityRating = existingGame.maturityRating ?: newGame.maturityRating
                        newGame.trailerUrl = existingGame.trailerUrl ?: newGame.trailerUrl
                        newGame.screenshots =
                            existingGame.screenshots?.takeIf { it.isNotEmpty() } ?: newGame.screenshots
                        newGame.genres = existingGame.genres?.takeIf { it.isNotEmpty() } ?: newGame.genres
                        newGame.systemRequirements =
                            existingGame.systemRequirements?.takeIf { it.isNotEmpty() } ?: newGame.systemRequirements
                        newGame.otherStores =
                            existingGame.otherStores?.takeIf { it.isNotEmpty() } ?: newGame.otherStores

                        newGame.lastEnrichedAt = existingGame.lastEnrichedAt
                    }
                }
                newGame
            }

            return@withLock gameRepository.saveAll(gamesToSave)
        }
    }

    /**
     * Strips HTML tags and decodes common HTML entities from Steam storefront text.
     *
     * @param html Raw HTML string.
     * @return Sanitized plain-text string, or null if input was null/blank.
     */
    override fun cleanSteamHtml(html: String?): String? {
        if (html.isNullOrBlank()) return html
        return html.replace(Regex("<[^>]*>"), "")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
    }

    /**
     * Parses minimum and recommended system requirements HTML into structured [SystemRequirement] records.
     *
     * @param minHtml Minimum requirements HTML block from Steam.
     * @param recHtml Recommended requirements HTML block from Steam.
     * @return List of parsed [SystemRequirement] items.
     */
    private fun parseRequirements(minHtml: String?, recHtml: String?): List<SystemRequirement> {
        val list = mutableListOf<SystemRequirement>()

        if (!minHtml.isNullOrBlank()) {
            list.addAll(extractSpecs(minHtml, RequirementType.MINIMUM))
        }

        if (!recHtml.isNullOrBlank()) {
            list.addAll(extractSpecs(recHtml, RequirementType.MAXIMUM))
        }
        return list
    }

    /**
     * Regex extractor that identifies key-value pairs (e.g. `<strong>OS:</strong> Windows 10`)
     * within Steam hardware requirements HTML.
     *
     * @param html Requirements HTML string.
     * @param type Minimum or Recommended requirement categorization.
     * @return List of [SystemRequirement] key-value items.
     */
    private fun extractSpecs(html: String, type: RequirementType): List<SystemRequirement> {
        val specs = mutableListOf<SystemRequirement>()

        val pattern = Regex("<strong>(.*?):?</strong>\\s*(.*?)(?:<br>|</li>|$)", RegexOption.IGNORE_CASE)
        val matches = pattern.findAll(html)

        matches.forEach { matchResult ->
            val (key, value) = matchResult.destructured
            val cleanKey = cleanSteamHtml(key)?.replace("*", "")?.trim()?.removeSuffix(":") ?: ""
            val cleanValue = cleanSteamHtml(value)?.trim() ?: ""

            if (cleanKey.isNotBlank() && cleanValue.isNotBlank()) {
                specs.add(SystemRequirement(cleanKey, cleanValue, type.displayName))
            }
        }

        if (specs.isEmpty() && html.isNotBlank()) {
            val cleanHtml = cleanSteamHtml(html)?.trim() ?: ""
            if (cleanHtml.isNotEmpty()) {
                specs.add(SystemRequirement("Notes", cleanHtml, type.displayName))
            }
        }

        return specs
    }
}
