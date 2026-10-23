package com.treasure.treasurebackend.controller

import com.treasure.treasurebackend.dto.MessageResponse
import com.treasure.treasurebackend.dto.PlatformStatsDto
import com.treasure.treasurebackend.dto.UserStatusUpdateRequest
import com.treasure.treasurebackend.service.AdminService
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * REST controller handling administrative operations, platform telemetry, manual system
 * synchronizations, and user moderation within the Treasure Backend platform.
 *
 * All endpoints within this controller are secured via method-level authorization
 * (`@PreAuthorize`) enforcing specific administrative permissions (`admin:*`).
 *
 * @property adminService The administrative domain service providing business logic for
 *                        telemetry aggregation, manual job triggers, and user lifecycle moderation.
 */
@RestController
@RequestMapping("/admin")
class AdminController(
    private val adminService: AdminService
) {

    /**
     * Retrieves aggregated macro-level platform statistics and telemetry.
     *
     * Gathers operational metrics such as total registered users, active background sync jobs,
     * and total cataloged games from the persistence layer.
     *
     * Postman Specification: `GET /api/v1/admin/stats`
     *
     * @return [ResponseEntity] containing [PlatformStatsDto] with platform telemetry data and HTTP status 200 (OK).
     * @throws org.springframework.security.access.AccessDeniedException If the authenticated caller lacks the `admin:view_stats` authority.
     */
    @GetMapping("/stats")
    @PreAuthorize("hasAuthority('admin:view_stats')")
    suspend fun getPlatformStats(): ResponseEntity<PlatformStatsDto> {
        val stats = adminService.getPlatformStatistics()
        return ResponseEntity.ok(stats)
    }

    /**
     * Manually triggers an out-of-schedule, system-wide synchronization of game data
     * with external providers (such as ITAD, IGDB, and Steam).
     *
     * Generates a unique traceable job identifier to allow tracking of the initiated synchronization task.
     *
     * Postman Specification: `POST /api/v1/admin/sync/force`
     *
     * @return [ResponseEntity] containing a key-value [Map] with an acknowledgment `message`
     *         and a newly allocated `jobId`, alongside HTTP status 200 (OK).
     * @throws org.springframework.security.access.AccessDeniedException If the authenticated caller lacks the `admin:trigger_sync` authority.
     */
    @PostMapping("/sync/force")
    @PreAuthorize("hasAuthority('admin:trigger_sync')")
    suspend fun forceSystemSync(): ResponseEntity<Map<String, String>> {
        val resultMessage = adminService.triggerManualSync()

        val response = mapOf(
            "message" to resultMessage,
            "jobId" to "manual_sync_${System.currentTimeMillis()}"
        )
        return ResponseEntity.ok(response)
    }

    /**
     * Updates the operational status of an account (bans or unbans a user).
     *
     * When [UserStatusUpdateRequest.status] evaluates to `"BANNED"` (case-insensitive), the target
     * user is placed into a banned state, preventing subsequent authenticated interactions. Otherwise,
     * the target user is reinstated (unbanned).
     *
     * Postman Specification: `PUT /api/v1/admin/users/{userId}/status`
     *
     * @param userId The unique database identifier of the target user to moderate.
     * @param request [UserStatusUpdateRequest] containing the desired status string (e.g., "BANNED" or "ACTIVE").
     * @return [ResponseEntity] containing [MessageResponse] with confirmation of the status update and HTTP status 200 (OK).
     * @throws org.springframework.security.access.AccessDeniedException If the authenticated caller lacks the `admin:ban_user` authority.
     * @throws jakarta.persistence.EntityNotFoundException If no user exists matching the provided [userId].
     */
    @PutMapping("/users/{userId}/status")
    @PreAuthorize("hasAuthority('admin:ban_user')")
    suspend fun manageUserStatus(
        @PathVariable userId: Long,
        @RequestBody request: UserStatusUpdateRequest
    ): ResponseEntity<MessageResponse> {

        val resultMessage = if (request.status.equals("BANNED", ignoreCase = true)) {
            adminService.banUser(userId)
        } else {
            adminService.unbanUser(userId)
        }

        return ResponseEntity.ok(MessageResponse(resultMessage))
    }

    /**
     * Promotes a regular user account to an Administrator role.
     *
     * Grants the target user administrative privileges and associated authorities within the system.
     *
     * Endpoint Specification: `POST /api/v1/admin/users/{userId}/promote`
     *
     * @param userId The unique database identifier of the user to promote.
     * @return [ResponseEntity] containing [MessageResponse] confirming the role promotion and HTTP status 200 (OK).
     * @throws org.springframework.security.access.AccessDeniedException If the authenticated caller lacks the `admin:promote_user` authority.
     * @throws jakarta.persistence.EntityNotFoundException If no user exists matching the provided [userId].
     */
    @PostMapping("/users/{userId}/promote")
    @PreAuthorize("hasAuthority('admin:promote_user')")
    suspend fun promoteToAdmin(
        @PathVariable userId: Long
    ): ResponseEntity<MessageResponse> {
        val resultMessage = adminService.promoteUser(userId)
        return ResponseEntity.ok(MessageResponse(resultMessage))
    }

    /**
     * Demotes an Administrator account back to standard User status.
     *
     * Revokes elevated privileges from the target administrator account, preventing further administrative access.
     *
     * Endpoint Specification: `POST /api/v1/admin/users/{userId}/demote`
     *
     * @param userId The unique database identifier of the administrator to demote.
     * @return [ResponseEntity] containing [MessageResponse] confirming the role demotion and HTTP status 200 (OK).
     * @throws org.springframework.security.access.AccessDeniedException If the authenticated caller lacks the `admin:promote_user` authority.
     * @throws jakarta.persistence.EntityNotFoundException If no user exists matching the provided [userId].
     */
    @PostMapping("/users/{userId}/demote")
    @PreAuthorize("hasAuthority('admin:promote_user')")
    suspend fun demoteToUser(
        @PathVariable userId: Long
    ): ResponseEntity<MessageResponse> {
        val resultMessage = adminService.demoteUser(userId)
        return ResponseEntity.ok(MessageResponse(resultMessage))
    }
}
