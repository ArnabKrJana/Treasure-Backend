package com.treasure.treasurebackend.controller

import com.treasure.treasurebackend.dto.MessageResponse
import com.treasure.treasurebackend.dto.PlatformStatsDto
import com.treasure.treasurebackend.dto.UserStatusUpdateRequest
import com.treasure.treasurebackend.service.AdminService
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/admin")
class AdminController(
    private val adminService: AdminService
) {

    /**
     * Postman Spec: GET /api/v1/admin/stats
     */
    @GetMapping("/stats")
    @PreAuthorize("hasAuthority('admin:view_stats')")
    suspend fun getPlatformStats(): ResponseEntity<PlatformStatsDto> {
        val stats = adminService.getPlatformStatistics()
        return ResponseEntity.ok(stats)
    }

    /**
     * Postman Spec: POST /api/v1/admin/sync/force
     */
    @PostMapping("/sync/force")
    @PreAuthorize("hasAuthority('admin:trigger_sync')")
    suspend fun forceSystemSync(): ResponseEntity<Map<String, String>> {
        val resultMessage = adminService.triggerManualSync()

        // Postman expects a message and a jobId
        val response = mapOf(
            "message" to resultMessage,
            "jobId" to "manual_sync_${System.currentTimeMillis()}"
        )
        return ResponseEntity.ok(response)
    }

    /**
     * Postman Spec: PUT /api/v1/admin/users/{userId}/status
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
     * Custom Endpoint: POST /api/v1/admin/users/{userId}/promote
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
     * Custom Endpoint: POST /api/v1/admin/users/{userId}/demote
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