package com.treasure.treasurebackend.controller

import com.treasure.treasurebackend.dto.DriveAccessRequest
import com.treasure.treasurebackend.dto.DriveAccessResponse
import com.treasure.treasurebackend.dto.DriveSyncRequest
import com.treasure.treasurebackend.dto.DriveSyncStatusResponse
import com.treasure.treasurebackend.dto.MessageResponse
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.service.AuthService
import com.treasure.treasurebackend.service.DriveSyncService
import com.treasure.treasurebackend.service.impl.AuthServiceImpl
import com.treasure.treasurebackend.util.extractAccessToken
import io.swagger.v3.oas.annotations.Parameter
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/users")
class UserController(
    private val authService: AuthService,
    private val driveSyncService: DriveSyncService
) {
    @PostMapping("/me/drive/link")
    fun linkGoogleDrive(
      @Parameter(hidden = true)  @AuthenticationPrincipal user: User?,
        @Valid @RequestBody request: DriveAccessRequest
    ): ResponseEntity<DriveAccessResponse> {

        // Safety check: Our SecurityConfig should block unauthenticated users
        //Xtra precusion for authenticated user not to be null
        if (user == null) {
            throw IllegalStateException("You must be logged in to link Google Drive.")
        }

        // Pass the user and the one-time code to the Service
        val response = authService.linkGoogleDrive(user, request.serverAuthCode)

        return ResponseEntity.ok(response)
    }

    @DeleteMapping("/me")
    fun deleteMyAccount(
        @Parameter(hidden = true) @AuthenticationPrincipal user: User,
        @Parameter(hidden = true) httpRequest: HttpServletRequest
    ): ResponseEntity<MessageResponse> {

        val accessToken = httpRequest.extractAccessToken()
        authService.deleteAccount(user, accessToken)

        return ResponseEntity.ok(MessageResponse("Account successfully deleted"))
    }

    @PostMapping("/me/drive/sync")
    suspend fun queueDriveSync(
        @Parameter(hidden = true) @AuthenticationPrincipal user: User?,
        @Valid @RequestBody request: DriveSyncRequest
    ): ResponseEntity<MessageResponse> {
        if (user == null) throw IllegalStateException("Must be logged in.")

        val message = driveSyncService.queueImagesForSync(user, request.items)
        return ResponseEntity.accepted().body(MessageResponse(message))
    }

    @PostMapping("/me/drive/sync/status")
    suspend fun checkDriveSyncStatus(
      @Parameter(hidden = true)  @AuthenticationPrincipal user: User?,
        @RequestBody gameIds: List<String>
    ): ResponseEntity<List<DriveSyncStatusResponse>> {
        if (user == null) throw IllegalStateException("Must be logged in.")

        val statuses = driveSyncService.checkSyncStatus(user.id, gameIds)
        return ResponseEntity.ok(statuses)
    }


}