package com.treasure.treasurebackend.service

import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.entity.enums.Role
import com.treasure.treasurebackend.entity.enums.UserStatus
import com.treasure.treasurebackend.job.GameSyncJob
import com.treasure.treasurebackend.repository.GameRepository
import com.treasure.treasurebackend.repository.UserRepository
import com.treasure.treasurebackend.repository.WishlistItemRepository
import com.treasure.treasurebackend.service.impl.AdminServiceImpl
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.data.redis.core.RedisTemplate
import java.util.Optional
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AdminServiceImplTest {

    private val userRepository: UserRepository = mockk()
    private val wishlistRepository: WishlistItemRepository = mockk()
    private val gameRepository: GameRepository = mockk()
    private val gameSyncJob: GameSyncJob = mockk()
    private val redisTemplate: RedisTemplate<String, Any> = mockk()

    private val superAdminEmail = "root@treasure.dev"
    private lateinit var adminService: AdminServiceImpl

    @BeforeEach
    fun setUp() {
        adminService = AdminServiceImpl(
            userRepository = userRepository,
            wishlistRepository = wishlistRepository,
            gameRepository = gameRepository,
            gameSyncJob = gameSyncJob,
            redisTemplate = redisTemplate,
            superAdminEmail = superAdminEmail
        )
    }

    @Test
    fun `getPlatformStatistics aggregates counts from all repositories`() = runTest {
        every { userRepository.count() } returns 120L
        every { userRepository.countByStatus(UserStatus.BANNED) } returns 3L
        every { userRepository.countByRole(Role.ADMIN) } returns 2L
        every { wishlistRepository.count() } returns 450L
        every { gameRepository.count() } returns 800L

        val stats = adminService.getPlatformStatistics()

        assertEquals(120L, stats.totalUsers)
        assertEquals(3L, stats.totalBannedUsers)
        assertEquals(2L, stats.totalAdmins)
        assertEquals(450L, stats.totalWishlistedGames)
        assertEquals(800L, stats.totalGamesInDatabase)
    }

    @Test
    fun `banUser prevents banning super admin with SecurityException`() = runTest {
        val superAdmin = User(id = 1L, email = superAdminEmail, role = Role.ADMIN)
        every { userRepository.findById(1L) } returns Optional.of(superAdmin)

        assertFailsWith<SecurityException> {
            adminService.banUser(1L)
        }

        verify(exactly = 0) { userRepository.save(any()) }
        verify(exactly = 0) { redisTemplate.delete(any<String>()) }
    }

    @Test
    fun `banUser updates status, saves user, and evicts Redis session cache`() = runTest {
        val target = User(id = 25L, email = "toxic@treasure.dev", status = UserStatus.ACTIVE)
        every { userRepository.findById(25L) } returns Optional.of(target)
        every { userRepository.save(target) } returns target
        every { redisTemplate.delete("user:25") } returns true

        val message = adminService.banUser(25L)

        assertEquals(UserStatus.BANNED, target.status)
        assertEquals("User toxic@treasure.dev has been globally banned.", message)
        verify(exactly = 1) { userRepository.save(target) }
        verify(exactly = 1) { redisTemplate.delete("user:25") }
    }

    @Test
    fun `banUser throws IllegalArgumentException when user does not exist`() = runTest {
        every { userRepository.findById(999L) } returns Optional.empty()

        assertFailsWith<IllegalArgumentException> {
            adminService.banUser(999L)
        }
    }

    @Test
    fun `unbanUser restores ACTIVE status and evicts Redis cache`() = runTest {
        val bannedUser = User(id = 25L, email = "redeemed@treasure.dev", status = UserStatus.BANNED)
        every { userRepository.findById(25L) } returns Optional.of(bannedUser)
        every { userRepository.save(bannedUser) } returns bannedUser
        every { redisTemplate.delete("user:25") } returns true

        val message = adminService.unbanUser(25L)

        assertEquals(UserStatus.ACTIVE, bannedUser.status)
        assertEquals("User redeemed@treasure.dev has been restored.", message)
        verify(exactly = 1) { redisTemplate.delete("user:25") }
    }

    @Test
    fun `promoteUser returns early when user is already ADMIN`() = runTest {
        val admin = User(id = 5L, email = "mod@treasure.dev", role = Role.ADMIN)
        every { userRepository.findById(5L) } returns Optional.of(admin)

        val message = adminService.promoteUser(5L)

        assertEquals("User is already an Admin.", message)
        verify(exactly = 0) { userRepository.save(any()) }
        verify(exactly = 0) { redisTemplate.delete(any<String>()) }
    }

    @Test
    fun `promoteUser upgrades USER to ADMIN and evicts Redis cache`() = runTest {
        val user = User(id = 6L, email = "member@treasure.dev", role = Role.USER)
        every { userRepository.findById(6L) } returns Optional.of(user)
        every { userRepository.save(user) } returns user
        every { redisTemplate.delete("user:6") } returns true

        val message = adminService.promoteUser(6L)

        assertEquals(Role.ADMIN, user.role)
        assertEquals("User member@treasure.dev promoted to ADMIN.", message)
        verify(exactly = 1) { userRepository.save(user) }
        verify(exactly = 1) { redisTemplate.delete("user:6") }
    }

    @Test
    fun `triggerManualSync invokes Tier 1 fast sync job`() = runTest {
        every { gameSyncJob.executeTier1FastSync() } just runs

        val message = adminService.triggerManualSync()

        assertEquals("Manual sync triggered successfully and database is pre-warmed.", message)
        verify(exactly = 1) { gameSyncJob.executeTier1FastSync() }
    }
}
