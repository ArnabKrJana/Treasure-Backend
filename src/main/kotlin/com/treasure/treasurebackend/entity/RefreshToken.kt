package com.treasure.treasurebackend.entity

import jakarta.persistence.*
import java.time.Instant

/**
 * JPA entity representing a persistent refresh token issued for user authentication sessions.
 *
 * Facilitates secure JWT rotation and multi-device session management. Each token record links
 * to an authenticated [User] and specifies an explicit expiration timestamp after which the token
 * can no longer be used to issue new short-lived access tokens.
 *
 * @property id Unique numeric identifier generated automatically by the database sequence.
 * @property token Cryptographically random unique token string passed by the client during token refresh operations.
 * @property user Owning [User] associated with this authentication session.
 * @property expiryDate [Instant] at which this refresh token expires and becomes invalid.
 */
@Entity
@Table(name = "refresh_tokens")
class RefreshToken(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(nullable = false, unique = true)
    val token: String,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", nullable = false)
    val user: User,

    @Column(nullable = false)
    val expiryDate: Instant
) {
    /**
     * Compares equality based on persistent entity identifier.
     *
     * @param other The object to compare with this token instance.
     * @return `true` if both instances represent the same persisted token record, `false` otherwise.
     */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RefreshToken) return false
        return id != 0L && id == other.id
    }

    /**
     * Generates a stable hash code based on the runtime entity class.
     *
     * @return Entity hash code.
     */
    override fun hashCode(): Int = javaClass.hashCode()

    /**
     * Returns a string representation of the refresh token.
     *
     * Note: The associated [user] relationship is intentionally omitted to avoid triggering
     * unexpected lazy-loading or throwing [org.hibernate.LazyInitializationException] outside
     * active transactions.
     *
     * @return Formatted string containing token identifier and expiry timestamp.
     */
    override fun toString(): String {
        return "RefreshToken(id=$id, expiryDate=$expiryDate)"
    }
}
