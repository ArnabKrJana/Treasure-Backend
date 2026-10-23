package com.treasure.treasurebackend.repository

import com.treasure.treasurebackend.entity.RefreshToken
import com.treasure.treasurebackend.entity.User
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

/**
 * Spring Data JPA repository for [RefreshToken] persistence and session management.
 *
 * Supports JWT authentication workflows by looking up hashed refresh tokens, removing
 * specific tokens upon single-session logout, and purging all active sessions for a user
 * during administrative revocation or account bans.
 */
@Repository
interface RefreshTokenRepository : JpaRepository<RefreshToken, Long> {

    /**
     * Finds a refresh token record matching the provided cryptographic token hash.
     *
     * Used during token refresh requests to verify token validity, check expiration,
     * and identify the associated user.
     *
     * @param token The cryptographically hashed token string.
     * @return The matching [RefreshToken] if found, or `null` otherwise.
     */
    fun findByToken(token: String): RefreshToken?

    /**
     * Deletes a specific refresh token by its hashed value.
     *
     * Invoked during single-device user logout to invalidate only the calling device's session.
     *
     * @param token The hashed token string to delete.
     */
    fun deleteByToken(token: String)

    /**
     * Deletes all refresh tokens belonging to the specified user.
     *
     * Invoked during administrative moderation (e.g., banning a user) or global password resets
     * to terminate all active sessions across all devices immediately.
     *
     * @param user The [User] whose refresh tokens should be purged.
     */
    fun deleteByUser(user: User)
}
