package com.treasure.treasurebackend.controller

import com.treasure.treasurebackend.dto.DriveAccessRequest
import com.treasure.treasurebackend.dto.DriveAccessResponse
import com.treasure.treasurebackend.dto.DriveSyncRequest
import com.treasure.treasurebackend.dto.DriveSyncStatusResponse
import com.treasure.treasurebackend.dto.MessageResponse
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.service.AuthService
import com.treasure.treasurebackend.service.DriveSyncService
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

/**
 * REST controller managing authenticated user profile operations, cloud storage linking,
 * background cloud synchronization for game media, and account self-deletion.
 *
 * All endpoints under `/users` require authentication and operate in the context of the
 * currently authenticated user resolved via [AuthenticationPrincipal].
 *
 * @property authService The authentication and account management service handling user account lifecycle
 *                       and OAuth2 Google Drive credential exchange.
 * @property driveSyncService The Google Drive synchronization service handling message queueing and
 *                            tracking asynchronous cloud sync statuses.
 */
@RestController
@RequestMapping("/users")
class UserController(
    private val authService: AuthService,
    private val driveSyncService: DriveSyncService
) {

    /**
     * Links the authenticated user's account to their personal Google Drive.
     *
     * Takes an OAuth2 authorization server code ([DriveAccessRequest.serverAuthCode]) supplied
     * by the frontend/mobile client, exchanges it with Google's OAuth2 token endpoint for long-lived
     * refresh and access credentials, and persists them securely for background backups.
     *
     * Endpoint Specification: `POST /api/v1/users/me/drive/link`
     *
     * @param user The authenticated [User] entity injected by Spring Security context.
     * @param request [DriveAccessRequest] containing the one-time Google OAuth2 server authorization code.
     * @return [ResponseEntity] containing [DriveAccessResponse] confirming cloud storage linking and HTTP status 200 (OK).
     * @throws IllegalStateException If invoked without an authenticated user context.
     */
    @PostMapping("/me/drive/link")
    fun linkGoogleDrive(
        @Parameter(hidden = true) @AuthenticationPrincipal user: User?,
        @Valid @RequestBody request: DriveAccessRequest
    ): ResponseEntity<DriveAccessResponse> {
        if (user == null) {
            throw IllegalStateException("You must be logged in to link Google Drive.")
        }

        val response = authService.linkGoogleDrive(user, request.serverAuthCode)

        return ResponseEntity.ok(response)
    }

    /**
     * Permanently deletes the authenticated user's account and associated data.
     *
     * Removes user records from the database, revokes active refresh tokens, blacklists the current
     * access token, and terminates all active sessions.
     *
     * Endpoint Specification: `DELETE /api/v1/users/me`
     *
     * @param user The authenticated [User] requesting account termination.
     * @param httpRequest The incoming [HttpServletRequest] used to extract the Bearer token for revocation.
     * @return [ResponseEntity] containing [MessageResponse] with confirmation of account deletion and HTTP status 200 (OK).
     */
    @DeleteMapping("/me")
    fun deleteMyAccount(
        @Parameter(hidden = true) @AuthenticationPrincipal user: User,
        @Parameter(hidden = true) httpRequest: HttpServletRequest
    ): ResponseEntity<MessageResponse> {

        val accessToken = httpRequest.extractAccessToken()
        authService.deleteAccount(user, accessToken)

        return ResponseEntity.ok(MessageResponse("Account successfully deleted"))
    }

    /**
     * Dispatches game artwork and media assets to the background synchronization queue.
     *
     * Publishes a cloud synchronization event to RabbitMQ to upload designated game images
     * to the user's linked Google Drive without blocking the HTTP request thread.
     *
     * Endpoint Specification: `POST /api/v1/users/me/drive/sync`
     *
     * @param user The authenticated [User] initiating the asset sync.
     * @param request [DriveSyncRequest] containing the collection of items to synchronize.
     * @return [ResponseEntity] containing [MessageResponse] with acknowledgment of queue dispatch and HTTP status 202 (Accepted).
     * @throws IllegalStateException If the request is dispatched without an authenticated user.
     */
    @PostMapping("/me/drive/sync")
    suspend fun queueDriveSync(
        @Parameter(hidden = true) @AuthenticationPrincipal user: User?,
        @Valid @RequestBody request: DriveSyncRequest
    ): ResponseEntity<MessageResponse> {
        if (user == null) throw IllegalStateException("Must be logged in.")

        val message = driveSyncService.queueImagesForSync(user, request.items)
        return ResponseEntity.accepted().body(MessageResponse(message))
    }

    /**
     * Checks the asynchronous cloud synchronization status for specific game items.
     *
     * Queries the persistence layer for the sync progress, logs, and status (e.g., PENDING, COMPLETED, FAILED)
     * corresponding to the provided game identifiers for the authenticated user.
     *
     * Endpoint Specification: `POST /api/v1/users/me/drive/sync/status`
     *
     * @param user The authenticated [User] querying sync progress.
     * @param gameIds Collection of game ID strings whose synchronization states are being polled.
     * @return [ResponseEntity] containing a list of [DriveSyncStatusResponse] objects and HTTP status 200 (OK).
     * @throws IllegalStateException If called without an active authenticated user.
     */
    @PostMapping("/me/drive/sync/status")
    suspend fun checkDriveSyncStatus(
        @Parameter(hidden = true) @AuthenticationPrincipal user: User?,
        @RequestBody gameIds: List<String>
    ): ResponseEntity<List<DriveSyncStatusResponse>> {
        if (user == null) throw IllegalStateException("Must be logged in.")

        val statuses = driveSyncService.checkSyncStatus(user.id, gameIds)
        return ResponseEntity.ok(statuses)
    }
}
