package com.treasure.treasurebackend.service.impl

import com.treasure.treasurebackend.repository.WishlistItemRepository
import com.treasure.treasurebackend.dto.PlatformStatsDto
import com.treasure.treasurebackend.entity.enums.Role
import com.treasure.treasurebackend.entity.enums.UserStatus
import com.treasure.treasurebackend.job.GameSyncJob
import com.treasure.treasurebackend.repository.GameRepository
import com.treasure.treasurebackend.repository.UserRepository

import com.treasure.treasurebackend.service.AdminService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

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

    override suspend fun triggerManualSync(): String = withContext(Dispatchers.IO) {
        // Fire the background job synchronously
        gameSyncJob.executeTier1FastSync()
        return@withContext "Manual sync triggered successfully and database is pre-warmed."
    }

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

    @Transactional
    override suspend fun banUser(userId: Long): String = withContext(Dispatchers.IO) {
        val user = userRepository.findByIdOrNull(userId)
            ?: throw IllegalArgumentException("User not found.")

        // THE SAFETY LOCK
        if (user.email == superAdminEmail) {
            throw SecurityException("Nice try! You cannot ban the Super Admin.")
        }

        user.status = UserStatus.BANNED
        userRepository.save(user)

        // Wipe their cached session so the JWT filter rejects them immediately
        redisTemplate.delete("user:$userId")

        return@withContext "User ${user.email} has been globally banned."
    }

    @Transactional
    override suspend fun unbanUser(userId: Long): String = withContext(Dispatchers.IO) {
        val user = userRepository.findByIdOrNull(userId)
            ?: throw IllegalArgumentException("User not found.")

        user.status = UserStatus.ACTIVE
        userRepository.save(user)
        redisTemplate.delete("user:$userId")

        return@withContext "User ${user.email} has been restored."
    }

    @Transactional
    override suspend fun promoteUser(userId: Long): String = withContext(Dispatchers.IO) {
        val user = userRepository.findByIdOrNull(userId)
            ?: throw IllegalArgumentException("User not found.")

        if (user.role == Role.ADMIN) {
            return@withContext "User is already an Admin."
        }

        user.role = Role.ADMIN
        userRepository.save(user)

        // Wipe cache so their next request gets the new Admin authorities
        redisTemplate.delete("user:$userId")

        return@withContext "User ${user.email} promoted to ADMIN."
    }

    @Transactional
    override suspend fun demoteUser(userId: Long): String = withContext(Dispatchers.IO) {
        val user = userRepository.findByIdOrNull(userId)
            ?: throw IllegalArgumentException("User not found.")

        //THE SAFETY LOCK
        if (user.email == superAdminEmail) {
            throw SecurityException("Action Denied: The Super Admin cannot be demoted.")
        }

        if (user.role == Role.USER) {
            return@withContext "User is already a standard User."
        }

        user.role = Role.USER
        userRepository.save(user)

        // Wipe cache so they immediately lose Admin authorities
        redisTemplate.delete("user:$userId")

        return@withContext "User ${user.email} demoted to standard USER."
    }
}