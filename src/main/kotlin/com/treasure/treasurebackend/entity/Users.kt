package com.treasure.treasurebackend.entity

import com.fasterxml.jackson.annotation.JsonIgnore
import com.treasure.treasurebackend.entity.enums.Role
import com.treasure.treasurebackend.entity.enums.UserStatus
import jakarta.persistence.*
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import java.time.LocalDateTime

/**
 * Core JPA entity representing an application user account within the Treasure platform.
 *
 * Encapsulates profile identity, OAuth provider details, assigned role privileges ([Role]),
 * account moderation status ([UserStatus]), Google Drive OAuth integration tokens, and
 * bidirectional relationships for session tokens, wishlist bookmarks, and drive sync logs.
 *
 * Cascading delete policies ensure that deleting a user safely removes all associated
 * refresh tokens, wishlist entries, and synchronization logs.
 *
 * @property id Unique numeric identifier generated automatically by the database sequence.
 * @property email Unique email address identifying the user account.
 * @property providerId Unique subject identifier assigned by the OAuth2 identity provider (e.g., Google sub).
 * @property fullName User's full or display name retrieved from their identity profile.
 * @property profilePicture URL pointing to the user's avatar image or Google profile photo.
 * @property role Authorization level determining user access permissions ([Role]).
 * @property status Account status governing platform access and moderation ([UserStatus]).
 * @property driveLinked Indicates whether the user has successfully authorized Google Drive integration.
 * @property googleRefreshToken Long-lived OAuth2 refresh token used to interact with Google Drive on behalf of the user.
 * @property createdAt Timestamp indicating when the user record was initially created.
 * @property updatedAt Timestamp indicating when the user record was last modified.
 */
@Entity
@Table(name = "app_users")
class User(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(unique = true, nullable = false)
    val email: String,

    @Column(name = "provider_id", unique = true)
    var providerId: String? = null,

    @Column(name = "full_name")
    var fullName: String? = null,

    @Column(name = "profile_picture", length = 500)
    var profilePicture: String? = null,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var role: Role = Role.USER,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: UserStatus = UserStatus.ACTIVE,

    @Column(name = "drive_linked", nullable = false)
    var driveLinked: Boolean = false,

    @JsonIgnore
    @Column(name = "google_refresh_token")
    var googleRefreshToken: String? = null,

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    val createdAt: LocalDateTime? = null,

    @UpdateTimestamp
    @Column(name = "updated_at")
    val updatedAt: LocalDateTime? = null

) {
    /**
     * Active internal session refresh tokens issued to this user across devices.
     */
    @JsonIgnore
    @OneToMany(mappedBy = "user", cascade = [CascadeType.ALL], orphanRemoval = true)
    var refreshTokens: MutableList<RefreshToken> = mutableListOf()

    /**
     * Collection of game titles saved or bookmarked to this user's personal wishlist.
     */
    @JsonIgnore
    @OneToMany(mappedBy = "user", cascade = [CascadeType.ALL], orphanRemoval = true)
    var wishlistItems: MutableList<WishlistItem> = mutableListOf()

    /**
     * Audit logs tracking historical and pending Google Drive synchronization operations.
     */
    @JsonIgnore
    @OneToMany(mappedBy = "user", cascade = [CascadeType.ALL], orphanRemoval = true)
    var driveSyncLogs: MutableList<DriveSyncLog> = mutableListOf()

    /**
     * Compares user instances based on database identifier equality.
     *
     * @param other Object to compare with this user instance.
     * @return `true` if both represent the same persisted user record, `false` otherwise.
     */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is User) return false
        return id != 0L && id == other.id
    }

    /**
     * Returns a stable hash code based on the runtime entity class.
     *
     * @return Entity hash code.
     */
    override fun hashCode(): Int = javaClass.hashCode()

    /**
     * Returns a string representation containing key user identity attributes.
     *
     * @return Formatted string containing user id, email, role, and status.
     */
    override fun toString(): String {
        return "User(id=$id, email='$email', role=$role, status=$status)"
    }
}
