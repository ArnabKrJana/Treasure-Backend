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
import com.treasure.treasurebackend.util.toEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.slf4j.LoggerFactory
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.retry.annotation.Backoff
import org.springframework.retry.annotation.Retryable
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClientException
import java.net.SocketException
import java.time.Duration
import java.time.Instant

@Service
class GameServiceImpl(
    private val itadClient: ItadApiClient,
    private val igdbClient: IgdbApiClient,
    private val steamClient: SteamApiClient,
    private val gameRepository: GameRepository,
    private val redisTemplate: StringRedisTemplate
) : GameService {
    private val logger = LoggerFactory.getLogger(javaClass)

    // THE LOCK: Prevents simultaneous database inserts
    private val saveMutex = Mutex()

    @Retryable(
        retryFor = [
            RestClientException::class,
            SocketException::class,
            org.springframework.dao.DataIntegrityViolationException::class
        ],
        maxAttempts = 3,
        backoff = Backoff(delay = 2000, multiplier = 2.0)
    )
    override suspend fun getItadDealsPaged(category: String, page: Int, size: Int): Page<GameEntity> {
        val targetCategory = DealCategory.valueOf(category)
//        val pageRequest = PageRequest.of(page, size)
//        val cachedPage = gameRepository.findByCategoriesContaining(targetCategory, pageRequest)

        val pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "discountPercent"))
        val cachedPage = gameRepository.findByCategoriesContaining(targetCategory, pageRequest)

//        if (cachedPage.content.size == size) return cachedPage
        // Trick Spring into keeping 'last: false' so Android keeps scrolling!
        if (cachedPage.content.size == size) {
            val fakeTotalCount = ((page + 1) * size + 1).toLong()
            return PageImpl(cachedPage.content, pageRequest, fakeTotalCount)
        }

        val offset = page * size
        val sortParam = if (targetCategory == DealCategory.HOT_DEALS) "-hot" else "-cut"

//        val response = itadClient.getDeals("IN", sortParam, listOf(61, 35, 16), size, offset)
        val response = itadClient.getDeals("IN", sortParam, "61,35,16", size, offset)

        val fetchedEntities = response.list.map { it.toEntity(targetCategory) }
        val savedEntities = mergeAndSaveGames(fetchedEntities)

        val totalCount = if (response.hasMore) {
            ((page + 1) * size + 1).toLong()
        } else {
            (page * size + response.list.size).toLong()
        }

        return PageImpl(savedEntities, pageRequest, totalCount)
    }

    @Retryable(
        retryFor = [
            RestClientException::class,
            SocketException::class,
            org.springframework.dao.DataIntegrityViolationException::class // Add this!
        ],
        maxAttempts = 3,
        backoff = Backoff(delay = 2000, multiplier = 2.0)
    )
    override suspend fun getPlatformSpecificDealsPaged(page: Int, size: Int, platformId: Int): Page<GameEntity> {
        val targetCategory = if (platformId == 2) DealCategory.MAC_COMPATIBLE else DealCategory.LINUX_COMPATIBLE
//        val pageRequest = PageRequest.of(page, size)
//        val cachedPage = gameRepository.findByCategoriesContaining(targetCategory, pageRequest)

        val pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "discountPercent"))
        val cachedPage = gameRepository.findByCategoriesContaining(targetCategory, pageRequest)
//        if (cachedPage.hasContent()) return cachedPage

        if (cachedPage.content.size == size) {
            val fakeTotalCount = ((page + 1) * size + 1).toLong()
            return PageImpl(cachedPage.content, pageRequest, fakeTotalCount)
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

        return PageImpl(savedEntities, pageRequest, totalCount)
    }

    @Retryable(
        retryFor = [
            RestClientException::class,
            SocketException::class,
            org.springframework.dao.DataIntegrityViolationException::class // Add this!
        ],
        maxAttempts = 3,
        backoff = Backoff(delay = 2000, multiplier = 2.0)
    )
    override suspend fun getIgdbAnticipatedPaged(page: Int, size: Int): Page<GameEntity> = coroutineScope {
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

        return@coroutineScope PageImpl(savedEntities, pageRequest, totalCount)
    }

    override suspend fun searchGames(query: String): List<GameEntity> {
        try {
            // 🔥 FIX: We ONLY pass the query now. NO limit parameter!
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

    override suspend fun getEnrichedGameDetails(gameId: String): GameEntity = coroutineScope {
        val game = gameRepository.findById(gameId)
            .orElseThrow { RuntimeException("Game ID $gameId not found in database") }

        // THE FIX: Strict Cache Validation
        // Only return the cached game if we ACTUALLY got the Steam description last time.
        // If it's null, the previous enrichment failed, so we must try again!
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
                        // Stop silently swallowing errors!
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

            // THE FIX: Only stamp the time if we actually succeeded in getting data!
            lastEnrichedAt = if (steamResponse != null) Instant.now() else game.lastEnrichedAt
        )

        return@coroutineScope gameRepository.save(enrichedGame)
    }

    override suspend fun mergeAndSaveGames(fetchedGames: List<GameEntity>): List<GameEntity> {
        if (fetchedGames.isEmpty()) return emptyList()

        val uniqueEntities = fetchedGames.distinctBy { it.id }

        return saveMutex.withLock {
            val gameIds = uniqueEntities.map { it.id }

            // Because they wait in line, this fetch is always 100% accurate!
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

            // Spring Data JPA's saveAll() acts as an Upsert (Insert if new, Update if existing).
            // With the Mutex protecting it, this is now bulletproof.
            return@withLock gameRepository.saveAll(gamesToSave)
        }
    }

    override fun cleanSteamHtml(html: String?): String? {
        if (html.isNullOrBlank()) return html
        return html.replace(Regex("<[^>]*>"), "")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
    }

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