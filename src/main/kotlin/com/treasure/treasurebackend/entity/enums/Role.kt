package com.treasure.treasurebackend.entity.enums

enum class Role(val authorities: List<String>) {

    USER(
        listOf(
            "user:read",
            "wishlist:write"
        )
    ),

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