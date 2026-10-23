package com.treasure.treasurebackend.repository

import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.Role
import com.treasure.treasurebackend.entity.enums.UserStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

/**
 * Spring Data JPA repository for [User] entity persistence and identity lookups.
 *
 * Provides query methods for OAuth2 provider identity resolution, email lookups,
 * existence checks, and administrative user metric aggregations.
 */
@Repository
interface UserRepository : JpaRepository<User, Long> {

    /**
     * Finds a user account by their unique external OAuth2 provider subject identifier.
     *
     * Serves as the primary identity lookup mechanism for Google OAuth2 logins.
     *
     * @param providerId The immutable external identity provider subject ID.
     * @return The matching [User] entity, or `null` if no account exists with this provider ID.
     */
    fun findByProviderId(providerId: String): User?

    /**
     * Finds a user account by their registered email address.
     *
     * Used as a fallback account resolution mechanism or for account linking.
     *
     * @param email The email address to look up.
     * @return The matching [User] entity, or `null` if not found.
     */
    fun findByEmail(email: String): User?

    /**
     * Checks whether an account already exists with the given email address.
     *
     * Executes an optimized SQL `EXISTS` query without loading the user entity into memory.
     *
     * @param email The email address to verify.
     * @return `true` if an account exists with the email, `false` otherwise.
     */
    fun existsByEmail(email: String): Boolean

    /**
     * Counts the total number of users who have the specified account status.
     *
     * Used to compile platform metrics for administrative dashboards.
     *
     * @param status The [UserStatus] to count (e.g., ACTIVE, BANNED).
     * @return The count of users with the given status.
     */
    fun countByStatus(status: UserStatus): Long

    /**
     * Counts the total number of users who have the specified role.
     *
     * Used to compile platform metrics for administrative dashboards.
     *
     * @param role The [Role] to count (e.g., USER, ADMIN).
     * @return The count of users with the given role.
     */
    fun countByRole(role: Role): Long
}
