package com.treasure.treasurebackend.entity

import com.fasterxml.jackson.annotation.JsonIgnore
import com.treasure.treasurebackend.entity.enums.Role
import com.treasure.treasurebackend.entity.enums.UserStatus
import jakarta.persistence.*
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import java.time.LocalDateTime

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

    // This is the external Google Drive token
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
    // --- BIDIRECTIONAL RELATIONSHIPS FOR CASCADING DELETES ---

    // These are the internal app tokens for multi-device login
    @JsonIgnore
    @OneToMany(mappedBy = "user", cascade = [CascadeType.ALL], orphanRemoval = true)
    var refreshTokens: MutableList<RefreshToken> = mutableListOf()

    // The user's saved games
    @JsonIgnore
    @OneToMany(mappedBy = "user", cascade = [CascadeType.ALL], orphanRemoval = true)
    var wishlistItems: MutableList<WishlistItem> = mutableListOf()

    @JsonIgnore
    @OneToMany(mappedBy = "user", cascade = [CascadeType.ALL], orphanRemoval = true)
    var driveSyncLogs: MutableList<DriveSyncLog> = mutableListOf()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is User) return false
        return id != 0L && id == other.id
    }

    override fun hashCode(): Int = javaClass.hashCode()

    override fun toString(): String {
        return "User(id=$id, email='$email', role=$role, status=$status)"
    }
}