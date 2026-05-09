package com.treasure.treasurebackend.client

import com.treasure.treasurebackend.dto.IgdbCountDto
import com.treasure.treasurebackend.dto.IgdbGameDto
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.service.annotation.PostExchange

interface IgdbApiClient {
    // Notice how clean this is now! We can map directly to the List<IgdbGameDto> we made earlier.
    @PostExchange("/games")
    fun fetchGames(@RequestBody apicalypseQuery: String): List<IgdbGameDto>
    @PostExchange("/games/count")
    fun fetchGamesCount(@RequestBody apicalypseQuery: String): IgdbCountDto
}