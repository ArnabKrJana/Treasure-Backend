package com.treasure.treasurebackend.service

import com.treasure.treasurebackend.dto.PlatformStatsDto

/**
 * Service contract defining administrative operations, system maintenance,
 * platform telemetry aggregation, and user moderation.
 */
interface AdminService {

    /**
     * Manually triggers the game catalog synchronization job (Tier 1 Fast Sync),
     * bypassing the scheduled cron schedule and pre-warming the database.
     *
     * @return A confirmation message indicating the manual sync has executed and data is pre-warmed.
     */
    suspend fun triggerManualSync(): String

    /**
     * Aggregates platform-wide statistical metrics from the database, including
     * total registered users, banned accounts, administrators, wishlisted items, and cataloged games.
     *
     * @return [PlatformStatsDto] containing platform operational metrics for dashboard visualization.
     */
    suspend fun getPlatformStatistics(): PlatformStatsDto

    /**
     * Bans a user account by unique database ID, revoking active permissions and
     * invalidating their cached session in Redis.
     *
     * @param userId The unique database identifier of the user to ban.
     * @return A confirmation message stating the user has been banned.
     * @throws IllegalArgumentException If no user exists with the given [userId].
     * @throws SecurityException If attempting to ban the protected Super Administrator.
     */
    suspend fun banUser(userId: Long): String

    /**
     * Restores a previously banned user account back to active status,
     * evicting stale cached session data from Redis.
     *
     * @param userId The unique database identifier of the user to reinstate.
     * @return A confirmation message confirming the user has been restored to active status.
     * @throws IllegalArgumentException If no user exists with the given [userId].
     */
    suspend fun unbanUser(userId: Long): String

    /**
     * Elevates a regular user account to Administrator status, granting elevated system privileges.
     *
     * @param userId The unique database identifier of the user to promote.
     * @return A confirmation message confirming the user's promotion to ADMIN.
     * @throws IllegalArgumentException If no user exists with the given [userId].
     */
    suspend fun promoteUser(userId: Long): String

    /**
     * Demotes an Administrator account back to standard User status.
     *
     * Ensures that the protected Super Administrator account cannot be demoted.
     *
     * @param userId The unique database identifier of the administrator to demote.
     * @return A confirmation message confirming the account has been demoted to USER.
     * @throws IllegalArgumentException If no user exists with the given [userId].
     * @throws SecurityException If attempting to demote the protected Super Administrator.
     */
    suspend fun demoteUser(userId: Long): String
}
