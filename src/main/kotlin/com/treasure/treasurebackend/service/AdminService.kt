package com.treasure.treasurebackend.service

import com.treasure.treasurebackend.dto.PlatformStatsDto


interface AdminService {

    // ==========================================
    // SYSTEM OPERATIONS (Authority: admin:trigger_sync)
    // ==========================================

    /**
     * Manually triggers the GameSyncJob (Tier 1 Fast Sync) bypassing the Cron schedule.
     * @return A success message indicating the sync has started.
     */
    suspend fun triggerManualSync(): String


    // ==========================================
    // ANALYTICS (Authority: admin:view_stats)
    // ==========================================

    /**
     * Aggregates total users, total wishlisted games, and other database metrics.
     * @return A DTO containing the statistical data for the dashboard.
     */
    suspend fun getPlatformStatistics(): PlatformStatsDto


    // ==========================================
    // USER MODERATION (Authority: admin:ban_user)
    // ==========================================

    /**
     * Changes a user's status to BANNED, instantly revoking their access and
     * blacklisting their current JWT token.
     * @param userId The ID of the user to ban.
     * @return A success message confirming the ban.
     */
    suspend fun banUser(userId: Long): String

    /**
     * Restores a banned user's status back to ACTIVE.
     * @param userId The ID of the user to unban.
     * @return A success message confirming the unban.
     */
    suspend fun unbanUser(userId: Long): String


    // ==========================================
    // ROLE MANAGEMENT (Authority: admin:promote_user)
    // ==========================================

    /**
     * Elevates a standard USER to ADMIN status.
     * @param userId The ID of the user to promote.
     * @return A success message confirming the promotion.
     */
    suspend fun promoteUser(userId: Long): String

    /**
     * Demotes an ADMIN back to a standard USER.
     * (Note: The implementation must ensure the Super Admin cannot be demoted).
     * @param userId The ID of the user to demote.
     * @return A success message confirming the demotion.
     */
    suspend fun demoteUser(userId: Long): String
}