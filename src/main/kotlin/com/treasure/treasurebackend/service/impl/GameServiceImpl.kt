package com.treasure.treasurebackend.service.impl

import com.treasure.treasurebackend.client.IgdbApiClient
import com.treasure.treasurebackend.client.ItadApiClient
import com.treasure.treasurebackend.client.SteamApiClient
import com.treasure.treasurebackend.entity.GameEntity
import com.treasure.treasurebackend.entity.StoreDeal
import com.treasure.treasurebackend.entity.SystemRequirement
import com.treasure.treasurebackend.repository.GameRepository
import com.treasure.treasurebackend.service.GameService
import com.treasure.treasurebackend.util.toEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import java.time.Instant

@Service
class GameServiceImpl(
    private val itadClient: ItadApiClient,
    private val igdbClient: IgdbApiClient,
    private val steamClient: SteamApiClient,
    private val gameRepository: GameRepository
) : GameService {

    // ========================================================================
    // 1. PAGINATION & BATCH FETCHING
    // ========================================================================

    override suspend fun getItadDealsPaged(category: String, page: Int, size: Int): Page<GameEntity> {
        val offset = page * size
        val sortParam = if (category == "HOT_DEALS") "-hot" else "-cut"

        val response = itadClient.getDeals("IN", sortParam, "61,35,16", size, offset)

        // Clean!
        val entities = response.list.map { it.toEntity(category) }

        gameRepository.saveAll(entities)
        return PageImpl(entities, PageRequest.of(page, size), response.list.size.toLong())
    }

    override suspend fun getPlatformSpecificDealsPaged(page: Int, size: Int, platformId: Int): Page<GameEntity> {
        val offset = page * size
        val overFetchSize = size * 3
        val response = itadClient.getDeals("IN", "-hot", "61,35,16", overFetchSize, offset)

        val filteredDeals = response.list.filter { deal ->
            deal.deal.platforms?.any { it.id == platformId } == true
        }.take(size)

        val categoryName = if (platformId == 2) "MAC_DEALS" else "LINUX_DEALS"

        // Clean!
        val entities = filteredDeals.map { it.toEntity(categoryName) }

        gameRepository.saveAll(entities)
        return PageImpl(entities, PageRequest.of(page, size), filteredDeals.size.toLong())
    }

    override suspend fun getIgdbAnticipatedPaged(page: Int, size: Int): Page<GameEntity> {
        val offset = page * size
        // Dynamically get the current Unix timestamp so it only fetches future games
        val currentUnixTime = System.currentTimeMillis() / 1000

        // Your exact Apicalypse query with dynamic variables injected
        val query = """
            fields name, cover.image_id, artworks.image_id, first_release_date, hypes, summary, genres.name, platforms.name, external_games.uid, external_games.category;
            where first_release_date > $currentUnixTime & game_type = 0 & platforms = (6);
            sort hypes desc;
            limit $size;
            offset $offset;
        """.trimIndent()

        val igdbGames = igdbClient.fetchGames(query)

        // Clean!
        val entities = igdbGames.map { it.toEntity("ANTICIPATED") }

        gameRepository.saveAll(entities)

        // We pass a rough estimate for total size since IGDB requires a separate /count query for exact totals
        return PageImpl(entities, PageRequest.of(page, size), 100L)
    }

    // ========================================================================
    // 2. SEARCH & ENRICHMENT
    // ========================================================================

    override suspend fun searchGames(query: String): List<GameEntity> {
        val results = itadClient.searchGames(query, 20)

        // Clean!
        val entities = results.map { it.toEntity() }

        return gameRepository.saveAll(entities)
    }

    override suspend fun getEnrichedGameDetails(gameId: String): GameEntity = coroutineScope {
        val game = gameRepository.findById(gameId).orElseThrow { RuntimeException("Game not found") }

        if (game.lastEnrichedAt != null) return@coroutineScope game

        val infoResponse = itadClient.getInfo("IN", gameId)
        val steamAppId = infoResponse.steamAppId?.toString()

        val steamJob = async(Dispatchers.IO) {
            if (steamAppId != null) {
                try { steamClient.getExtraData(steamAppId) } catch (e: Exception) { null }
            } else null
        }

        val itadOverviewJob = async(Dispatchers.IO) {
            try { itadClient.getPriceOverview("IN", "61,35,16", listOf(gameId)) } catch (e: Exception) { null }
        }

        val steamResponse = steamJob.await()?.get(steamAppId)?.data
        val overviewResponse = itadOverviewJob.await()?.prices?.firstOrNull { it.id == gameId }

        val reqs = mutableListOf<SystemRequirement>()
        steamResponse?.pcRequirements?.minimum?.let { reqs.add(SystemRequirement("Minimum", cleanSteamHtml(it), "MINIMUM")) }
        steamResponse?.pcRequirements?.recommended?.let { reqs.add(SystemRequirement("Recommended", cleanSteamHtml(it), "MAXIMUM")) }

        val deals = mutableListOf<StoreDeal>()
        overviewResponse?.current?.let { deal ->
            deals.add(StoreDeal(deal.shop.name, deal.url ?: "", deal.regular.amount, deal.price.amount))
        }

        val enrichedGame = game.copy(
            description = steamResponse?.shortDescription?.let { cleanSteamHtml(it) } ?: game.description,
            developer = steamResponse?.developers?.firstOrNull() ?: game.developer,
            publisher = steamResponse?.publishers?.firstOrNull() ?: game.publisher,
            franchise = null,
            releaseDate = steamResponse?.releaseDate?.date ?: game.releaseDate,
            maturityRating = steamResponse?.requiredAge?.toString() ?: game.maturityRating,
            trailerUrl = steamResponse?.movies?.firstOrNull()?.mp4?.hd ?: game.trailerUrl,
            // FIX: mapNotNull prevents the List<String?> error here too!
            screenshots = steamResponse?.screenshots?.mapNotNull { it.full } ?: game.screenshots,
            genres = steamResponse?.genres?.mapNotNull { it.description } ?: game.genres,
            systemRequirements = reqs.ifEmpty { game.systemRequirements },
            otherStores = deals.ifEmpty { game.otherStores },
            lastEnrichedAt = Instant.now()
        )

        return@coroutineScope gameRepository.save(enrichedGame)
    }

    // ========================================================================
    // 3. UTILITIES
    // ========================================================================

    override fun cleanSteamHtml(html: String?): String {
        if (html == null) return ""
        return html.replace(Regex("<.*?>"), "").trim()
    }
}