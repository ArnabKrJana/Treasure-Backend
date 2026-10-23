package com.treasure.treasurebackend.entity.enums

/**
 * Enumeration representing the operational and moderation status of a user account.
 */
enum class UserStatus {
    /**
     * Account is active and in good standing with unrestricted access according to assigned role.
     */
    ACTIVE,

    /**
     * Account has been suspended or banned by an administrator, restricting authenticated platform operations.
     */
    BANNED
}
