package com.treasure.treasurebackend.entity.enums

/**
 * Enumeration representing user security roles and their associated permission authorities.
 *
 * Each role defines a distinct tier of platform access mapped directly to granular
 * Spring Security authorization authority strings for method and endpoint security checks.
 *
 * @property authorities List of fine-grained permission tokens granted to this role.
 */
enum class Role(val authorities: List<String>) {

    /**
     * Standard registered user role granted access to personal profile data and wishlist management.
     */
    USER(
        listOf(
            "user:read",
            "wishlist:write"
        )
    ),

    /**
     * Elevated administrator role granted full platform administrative access, user moderation,
     * platform metrics monitoring, and synchronization pipeline controls.
     */
    ADMIN(
        listOf(
            "user:read",
            "wishlist:write",
            "admin:trigger_sync",
            "admin:view_stats",
            "admin:ban_user",
            "admin:promote_user"
        )
    )
}
