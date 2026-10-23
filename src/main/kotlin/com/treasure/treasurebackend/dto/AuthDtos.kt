package com.treasure.treasurebackend.dto

import com.treasure.treasurebackend.entity.enums.Role
import jakarta.validation.constraints.NotBlank

/**
 * Request payload for federated Google OAuth2 authentication.
 *
 * @property idToken The cryptographic OpenID Connect ID token issued by Google identity services.
 */
data class GoogleLoginRequest(
    @field:NotBlank(message = "idToken cannot be empty")
    val idToken: String
)

/**
 * Request payload for rotating an existing authentication session.
 *
 * @property refreshToken The raw refresh token string provided by the client.
 */
data class RefreshTokenRequest(
    @field:NotBlank(message = "refreshToken cannot be empty")
    val refreshToken: String
)

/**
 * Request payload for linking a user's Google Drive account.
 *
 * @property serverAuthCode One-time OAuth2 server authorization code to exchange for an offline refresh token.
 */
data class DriveAccessRequest(
    @field:NotBlank(message = "serverAuthCode cannot be empty")
    val serverAuthCode: String
)

/**
 * Authentication response payload returned upon successful login or session token refresh.
 *
 * @property accessToken The signed JWT Bearer access token used for authorizing subsequent requests.
 * @property refreshToken The raw refresh token string used to renew sessions upon access token expiration.
 * @property user [UserDto] containing public profile attributes of the authenticated user.
 */
data class AuthResponse(
    val accessToken: String,
    val refreshToken: String,
    val user: UserDto
)

/**
 * Generic API acknowledgment response containing a user-facing status message.
 *
 * @property message Informational or status message describing the outcome of an operation.
 */
data class MessageResponse(
    val message: String
)

/**
 * Response payload describing the result of a Google Drive account linking operation.
 *
 * @property message Informational status message describing the link outcome.
 * @property driveLinked `true` if Google Drive is currently linked, `false` otherwise.
 */
data class DriveAccessResponse(
    val message: String,
    val driveLinked: Boolean
)

/**
 * Data transfer representation of an authenticated user's public profile and permissions.
 *
 * @property id The unique database identifier of the user.
 * @property email The primary email address of the user.
 * @property fullName The display or full name associated with the user account, or null if unset.
 * @property profilePicture URL to the user's avatar image, or null if unset.
 * @property role The system authorization [Role] assigned to the user.
 */
data class UserDto(
    val id: Long,
    val email: String,
    val fullName: String?,
    val profilePicture: String?,
    val role: Role
)
