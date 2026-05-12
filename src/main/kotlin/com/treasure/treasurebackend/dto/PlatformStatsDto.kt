package com.treasure.treasurebackend.dto

data class PlatformStatsDto(
    val totalUsers: Long,
    val totalBannedUsers: Long,
    val totalAdmins: Long,
    val totalWishlistedGames: Long,
    val totalGamesInDatabase: Long
)