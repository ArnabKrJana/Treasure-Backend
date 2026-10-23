package com.treasure.treasurebackend.util

/**
 * Configuration constants and cron expressions governing scheduled background jobs.
 *
 * Defines execution rates and schedules for the tiered background synchronization engine,
 * separating high-frequency deal updates from daily anticipated catalog updates and
 * weekly database garbage collection routines.
 */
data object JobConstants {

    /**
     * Fixed execution delay rate for Tier 1 fast synchronization and Tier 4 wishlist price updates.
     *
     * Set to 14,400,000 milliseconds (4 hours). Refreshes hot deals, lowest prices, and community-saved games.
     */
    const val TIER_1_FAST_SYNC_RATE = 14400000L

    /**
     * Cron expression for Tier 2 anticipated games synchronization.
     *
     * Configured as `"0 0 3 * * *"` to execute once daily at 3:00 AM server time (0 seconds, 0 minutes, 3 hours).
     * Synchronizes upcoming titles and community hype scores from IGDB.
     */
    const val TIER_2_DAILY_SYNC_CRON = "0 0 3 * * *"

    /**
     * Cron expression for Tier 3 database garbage collection and catalog pruning.
     *
     * Configured as `"0 0 4 * * SUN"` to execute weekly on Sunday at 4:00 AM server time.
     * Deletes orphaned game records not linked to active categories or user wishlists.
     */
    const val TIER_3_WEEKLY_GC_CRON = "0 0 4 * * SUN"
}
