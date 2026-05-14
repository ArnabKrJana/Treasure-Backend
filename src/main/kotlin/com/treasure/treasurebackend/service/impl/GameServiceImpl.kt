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
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service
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

    // ========================================================================
    // 1. PAGINATION & BATCH FETCHING
    // ========================================================================

    override suspend fun getItadDealsPaged(category: String, page: Int, size: Int): Page<GameEntity> {
        val pageRequest = PageRequest.of(page, size)

        // 1. DATABASE CACHE CHECK
        val cachedPage = gameRepository.findByCategory(category, pageRequest)
        if (cachedPage.hasContent()) {
            return cachedPage
        }

        // 2. CACHE MISS: Prepare ITAD Request
        val offset = page * size

        // Map the request to the correct ITAD sorting parameter based on your DealCategory enum
        val sortParam = if (category == DealCategory.HOT_DEALS.name) "-hot" else "-cut"

        // Fire the request to ITAD
        val response = itadClient.getDeals("IN", sortParam, listOf(61, 35, 16), size, offset)

        // 3. MAP & SAVE TO POSTGRESQL
        val entities = response.list.map { it.toEntity(category) }
        gameRepository.saveAll(entities)

        // 4. YOUR SKETCH LOGIC: The Dynamic Total Count Workaround
        val totalCount = if (response.hasMore) {
            // Fake a total size just large enough to force Spring/Android to request the next page
            ((page + 1) * size + 1).toLong()
        } else {
            // End of pagination reached! Lock in the exact final count.
            (page * size + response.list.size).toLong()
        }

        return PageImpl(entities, pageRequest, totalCount)
    }

    override suspend fun getPlatformSpecificDealsPaged(page: Int, size: Int, platformId: Int): Page<GameEntity> {
        val categoryName = if (platformId == 2) {
            DealCategory.MAC_COMPATIBLE.name
        } else {
            DealCategory.LINUX_COMPATIBLE.name
        }

        val pageRequest = PageRequest.of(page, size)

        // 1. DATABASE CACHE CHECK
        val cachedPage = gameRepository.findByCategory(categoryName, pageRequest)
        if (cachedPage.hasContent()) {
            return cachedPage
        }

        // 2. CACHE MISS: Prepare ITAD Request
        val offset = page * size
        val overFetchSize = size * 4

        // Fetching with "-hot" to ensure high-quality games surface first
        val response = itadClient.getDeals("IN", "-hot", listOf(61, 35, 16), overFetchSize, offset)

        // IN-MEMORY FILTER: Keep only games where the platform array contains our target ID
        val filteredDeals = response.list.filter { deal ->
            deal.deal.platforms?.any { it.id == platformId } == true
        }.take(size)

        // 3. MAP & SAVE TO POSTGRESQL
        val entities = filteredDeals.map { it.toEntity(categoryName) }
        gameRepository.saveAll(entities)

        // 4. DYNAMIC TOTAL COUNT (The Android Paging3 Fix)
        val totalCount = if (response.hasMore && filteredDeals.size == size) {
            ((page + 1) * size + 1).toLong()
        } else {
            (page * size + filteredDeals.size).toLong()
        }

        return PageImpl(entities, pageRequest, totalCount)
    }

    override suspend fun getIgdbAnticipatedPaged(page: Int, size: Int): Page<GameEntity> = coroutineScope {
        val pageRequest = PageRequest.of(page, size)

        // 1. DATABASE CACHE CHECK: Did we already fetch this specific page?
        val cachedPage =
            gameRepository.findByCategoryOrderByExpectedReleaseDateDesc(DealCategory.MOST_ANTICIPATED.name, pageRequest)
        if (cachedPage.hasContent()) {
            return@coroutineScope cachedPage
        }

        // 2. PREPARE APICALYPSE QUERIES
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

        // 3. REDIS CACHE CHECK FOR TOTAL COUNT
        val redisCountKey = "igdb:anticipated:total_count"
        val cachedCountStr = redisTemplate.opsForValue().get(redisCountKey)


        // We always fetch the games, but we ONLY fetch the count if Redis doesn't have it!
        val gamesJob = async(Dispatchers.IO) { igdbClient.fetchGames(dataQuery) }

        val countJob = if (cachedCountStr == null) {
            async(Dispatchers.IO) { igdbClient.fetchGamesCount(countQuery) }
        } else null

        // Wait for network calls to finish
        val igdbGames = gamesJob.await()

        // 5. RESOLVE TOTAL COUNT
        val totalCount: Long = if (cachedCountStr != null) {
            cachedCountStr.toLong()
        } else {
            // It was a Cache Miss. Extract the count and save it to Redis for 12 hours!
            val freshCount = countJob?.await()?.count ?: 0L
            redisTemplate.opsForValue().set(redisCountKey, freshCount.toString(), Duration.ofHours(12))
            freshCount
        }

        // 6. MAP, SAVE & RETURN
        val entities = igdbGames.map { it.toEntity(DealCategory.MOST_ANTICIPATED.name) }
        gameRepository.saveAll(entities)

        return@coroutineScope PageImpl(entities, pageRequest, totalCount)
    }
    // ========================================================================
    // 2. SEARCH & ENRICHMENT
    // ========================================================================

    override suspend fun searchGames(query: String): List<GameEntity> {
        // 1. Fetch search results from ITAD
        val results = itadClient.searchGames(query, 20)

        // 2. Map to lightweight GameEntities using our extension function from Mappers.kt
        val entities = results.map { it.toEntity() }

        // 3. Save to Postgres and return.
        // We save search results to the DB so that if the user clicks one,
        // it exists in the database for getEnrichedGameDetails to find!
        return gameRepository.saveAll(entities)
    }

    override suspend fun getEnrichedGameDetails(gameId: String): GameEntity = coroutineScope {
        // 1. Grab the base game from PostgreSQL
        val game = gameRepository.findById(gameId)
            .orElseThrow { RuntimeException("Game ID $gameId not found in database") }

        // 2. CACHE CHECK: If we already enriched it, return it instantly!
        if (game.lastEnrichedAt != null) {
            return@coroutineScope game
        }

        // 3. 💥 BRANCHING LOGIC: ITAD vs IGDB 💥
        val isAnticipated = game.category == DealCategory.MOST_ANTICIPATED.name

        // Variables to hold our parallel results
        var steamResponse: SteamGameDataDto? = null
        var overviewResponse: ItadOverviewPriceDto? = null

        if (isAnticipated) {
            // --- PATH A: UNRELEASED GAME (IGDB) ---
            // The 'gameId' is already a Steam ID (or IGDB ID). We skip ITAD entirely!
            try {
                // Assuming it's a Steam ID. If Steam returns null, it was an IGDB ID fallback.
                val response = steamClient.getExtraData(game.id)
                steamResponse = response[game.id]?.data
            } catch (e: Exception) {
                // Silently catch if the ID was an IGDB fallback that Steam doesn't recognize
            }
        } else {
            // --- PATH B: RELEASED GAME (ITAD) ---
            // 1. Find the Steam ID using the ITAD UUID
            val infoResponse = itadClient.getInfo("IN", gameId)
            val steamAppId = infoResponse.steamAppId?.toString()

            // 2. Parallel Fetch: Steam Details + ITAD Prices
            val steamJob = async(Dispatchers.IO) {
                if (steamAppId != null) {
                    try { steamClient.getExtraData(steamAppId) } catch (e: Exception) { null }
                } else null
            }

            val itadOverviewJob = async(Dispatchers.IO) {
                try { itadClient.getPriceOverview("IN", listOf(61, 35, 16), listOf(gameId)) } catch (e: Exception) { null }
            }

            steamResponse = steamJob.await()?.get(steamAppId)?.data
            overviewResponse = itadOverviewJob.await()?.prices?.firstOrNull { it.id == gameId }
        }

        // 4. Parse Requirements (Shared Logic)
        val reqs = parseRequirements(
            steamResponse?.pcRequirements?.minimum,
            steamResponse?.pcRequirements?.recommended
        )

        // 5. Parse Deals (Only exists for Path B)
        val deals = mutableListOf<StoreDeal>()
        overviewResponse?.current?.let { deal ->
            deals.add(StoreDeal(deal.shop.name, deal.url ?: "", deal.regular.amount, deal.price.amount))
        }

        // 6. Merge Everything Together
        val enrichedGame = game.copy(
            description = steamResponse?.shortDescription?.let { cleanSteamHtml(it) } ?: game.description,
            developer = steamResponse?.developers?.firstOrNull() ?: game.developer,
            publisher = steamResponse?.publishers?.firstOrNull() ?: game.publisher,
            franchise = null, // ITAD/Steam don't reliably provide franchise strings, so we leave null
            releaseDate = steamResponse?.releaseDate?.date ?: game.releaseDate,
            maturityRating = steamResponse?.requiredAge?.toString() ?: game.maturityRating,
            trailerUrl = steamResponse?.movies?.firstOrNull()?.mp4?.hd ?: game.trailerUrl,
            screenshots = steamResponse?.screenshots?.mapNotNull { it.full } ?: game.screenshots,
            genres = steamResponse?.genres?.mapNotNull { it.description } ?: game.genres,
            systemRequirements = reqs.ifEmpty { game.systemRequirements },
            otherStores = deals.ifEmpty { game.otherStores },
            lastEnrichedAt = Instant.now() // Mark it as Enriched!
        )

        // 7. Save the fully enriched row back to PostgreSQL and return to Android
        return@coroutineScope gameRepository.save(enrichedGame)
    }

    // ========================================================================
    // 3. UTILITIES
    // ========================================================================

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

        // Your exact regex pattern from Android!
        val pattern = Regex("<strong>(.*?):?</strong>\\s*(.*?)(?:<br>|</li>|$)", RegexOption.IGNORE_CASE)
        val matches = pattern.findAll(html)

        matches.forEach { matchResult ->
            val (key, value) = matchResult.destructured

            // We use our cleanSteamHtml utility here instead of Android's Html.fromHtml
            val cleanKey = cleanSteamHtml(key)?.replace("*", "")?.trim()?.removeSuffix(":") ?: ""
            val cleanValue = cleanSteamHtml(value)?.trim() ?: ""

            if (cleanKey.isNotBlank() && cleanValue.isNotBlank()) {
                specs.add(SystemRequirement(cleanKey, cleanValue, type.displayName))
            }
        }

        // Fallback for plain text formats
        if (specs.isEmpty() && html.isNotBlank()) {
            val cleanHtml = cleanSteamHtml(html)?.trim() ?: ""
            if (cleanHtml.isNotEmpty()) {
                specs.add(SystemRequirement("Notes", cleanHtml, type.displayName))
            }
        }

        return specs
    }
}