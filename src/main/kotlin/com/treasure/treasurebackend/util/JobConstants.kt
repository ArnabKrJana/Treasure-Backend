package com.treasure.treasurebackend.util

data object JobConstants {
    // TIER 1 & TIER 4: Fast Sync & Wishlist Price Engine (Runs every 4 hours)
    const val TIER_1_FAST_SYNC_RATE = 14400000L

    // TIER 2: Anticipated Games (Runs daily at 3:00 AM server time)
    // "0 0 3 * * *" = 0th sec, 0th min, 3rd hour, every day, every month, every day of week
    const val TIER_2_DAILY_SYNC_CRON = "0 0 3 * * *"

    // TIER 3: Garbage Collection (Runs weekly on Sunday at 4:00 AM server time)
    // "0 0 4 * * SUN" = 0th sec, 0th min, 4th hour, every day of month, every month, Sunday
    const val TIER_3_WEEKLY_GC_CRON = "0 0 4 * * SUN"
}