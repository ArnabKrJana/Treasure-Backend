package com.treasure.treasurebackend.service.impl

import com.treasure.treasurebackend.dto.PlatformStatsDto
import com.treasure.treasurebackend.entity.enums.Role
import com.treasure.treasurebackend.entity.enums.UserStatus
import com.treasure.treasurebackend.job.GameSyncJob
import com.treasure.treasurebackend.repository.GameRepository
import com.treasure.treasurebackend.repository.UserRepository
import com.treasure.treasurebackend.repository.WishlistItemRepository
import com.treasure.treasurebackend.service.AdminService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * Concrete implementation of [AdminService] providing platform analytics,
 * manual catalog synchronization dispatching, and user moderation workflows.
 *
 * All operations execute within the coroutine IO dispatcher context (`Dispatchers.IO`)
 * to prevent blocking server threads during database and Redis I/O.
 *
 * @property userRepository Repository interface for user entity data access.
 * @property wishlistRepository Repository interface for user wishlist item counts.
 * @property gameRepository Repository interface for cataloged game records.
 * @property gameSyncJob Scheduled synchronization component executed on-demand.
 * @property redisTemplate Template for managing cached user sessions in Redis.
 * @property superAdminEmail Configured email address of the system Super Administrator.
 */
@Service
class AdminServiceImpl(
    private val userRepository: UserRepository,
    private val wishlistRepository: WishlistItemRepository,
    private val gameRepository: GameRepository,
    private val gameSyncJob: GameSyncJob,
    private val redisTemplate: RedisTemplate<String, Any>,

    @Value("\${control.super-admin-email}")
    private val superAdminEmail: String
) : AdminService {

    /**
     * Executes the Tier 1 Fast Synchronization job manually and synchronously on an IO thread.
     *
     * Pre-warms the database with fresh game deals from external providers.
     *
     * @return Confirmation message indicating successful job execution.
     */
    override suspend fun triggerManualSync(): String = withContext(Dispatchers.IO) {
        gameSyncJob.executeTier1FastSync()
        return@withContext "Manual sync triggered successfully and database is pre-warmed."
    }

    /**
     * Queries database repositories to compute aggregated operational metrics.
     *
     * Gathers counts for total users, banned accounts, administrators, wishlisted items,
     * and games stored in the database.
     *
     * @return [PlatformStatsDto] containing all aggregated dashboard statistics.
     */
    override suspend fun getPlatformStatistics(): PlatformStatsDto = withContext(Dispatchers.IO) {
        val totalUsers = userRepository.count()
        val totalBanned = userRepository.countByStatus(UserStatus.BANNED)
        val totalAdmins = userRepository.countByRole(Role.ADMIN)
        val totalWishlists = wishlistRepository.count()
        val totalGames = gameRepository.count()

        return@withContext PlatformStatsDto(
            totalUsers = totalUsers,
            totalBannedUsers = totalBanned,
            totalAdmins = totalAdmins,
            totalWishlistedGames = totalWishlists,
            totalGamesInDatabase = totalGames
        )
    }

    /**
     * Bans a user account by ID, updating their status in PostgreSQL and evicting their cached session in Redis.
     *
     * Includes a critical safety lock preventing the Super Administrator account from being banned.
     *
     * @param userId The database identifier of the user to ban.
     * @return Confirmation message confirming the user has been globally banned.
     * @throws IllegalArgumentException If no user exists with the given [userId].
     * @throws SecurityException If attempting to ban the Super Administrator.
     */
    @Transactional
    override suspend fun banUser(userId: Long): String = withContext(Dispatchers.IO) {
        val user = userRepository.findByIdOrNull(userId)
            ?: throw IllegalArgumentException("User not found.")

        if (user.email == superAdminEmail) {
            throw SecurityException("Nice try! You cannot ban the Super Admin.")
        }

        user.status = UserStatus.BANNED
        userRepository.save(user)

        redisTemplate.delete("user:$userId")

        return@withContext "User ${user.email} has been globally banned."
    }

    /**
     * Reinstates a banned user back to active status in PostgreSQL and evicts their Redis cache entry.
     *
     * @param userId The database identifier of the user to unban.
     * @return Confirmation message confirming the user account is restored.
     * @throws IllegalArgumentException If no user exists with the given [userId].
     */
    @Transactional
    override suspend fun unbanUser(userId: Long): String = withContext(Dispatchers.IO) {
        val user = userRepository.findByIdOrNull(userId)
            ?: throw IllegalArgumentException("User not found.")

        user.status = UserStatus.ACTIVE
        userRepository.save(user)
        redisTemplate.delete("user:$userId")

        return@withContext "User ${user.email} has been restored."
    }

    /**
     * Promotes a standard user to Administrator status, evicting stale cached session permissions.
     *
     * @param userId The database identifier of the user to promote.
     * @return Confirmation message confirming promotion, or indicating the user is already an admin.
     * @throws IllegalArgumentException If no user exists with the given [userId].
     */
    @Transactional
    override suspend fun promoteUser(userId: Long): String = withContext(Dispatchers.IO) {
        val user = userRepository.findByIdOrNull(userId)
            ?: throw IllegalArgumentException("User not found.")

        if (user.role == Role.ADMIN) {
            return@withContext "User is already an Admin."
        }

        user.role = Role.ADMIN
        userRepository.save(user)

        redisTemplate.delete("user:$userId")

        return@withContext "User ${user.email} promoted to ADMIN."
    }

    /**
     * Demotes an Administrator back to standard User status.
     *
     * Enforces the safety lock preventing demotion of the protected Super Administrator account.
     * Evicts cached session data from Redis to immediately revoke administrative authorities.
     *
     * @param userId The database identifier of the administrator to demote.
     * @return Confirmation message confirming demotion, or indicating the user is already a standard user.
     * @throws IllegalArgumentException If no user exists with the given [userId].
     * @throws SecurityException If attempting to demote the Super Administrator.
     */
    @Transactional
    override suspend fun demoteUser(userId: Long): String = withContext(Dispatchers.IO) {
        val user = userRepository.findByIdOrNull(userId)
            ?: throw IllegalArgumentException("User not found.")

        if (user.email == superAdminEmail) {
            throw SecurityException("Action Denied: The Super Admin cannot be demoted.")
        }

        if (user.role == Role.USER) {
            return@withContext "User is already a standard User."
        }

        user.role = Role.USER
        userRepository.save(user)

        redisTemplate.delete("user:$userId")

        return@withContext "User ${user.email} demoted to standard USER."
    }
}
