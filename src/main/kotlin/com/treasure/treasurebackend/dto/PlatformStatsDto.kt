package com.treasure.treasurebackend.dto

/**
 * Platform operational statistics and telemetry data transfer object.
 *
 * @property totalUsers Total count of registered user accounts.
 * @property totalBannedUsers Total count of accounts with BANNED status.
 * @property totalAdmins Total count of users assigned the ADMIN role.
 * @property totalWishlistedGames Total count of active user wishlist associations.
 * @property totalGamesInDatabase Total count of unique video game entities persisted in the database.
 */
data class PlatformStatsDto(
    val totalUsers: Long,
    val totalBannedUsers: Long,
    val totalAdmins: Long,
    val totalWishlistedGames: Long,
    val totalGamesInDatabase: Long
)
