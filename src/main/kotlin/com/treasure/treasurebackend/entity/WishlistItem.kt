package com.treasure.treasurebackend.entity

import jakarta.persistence.*
import org.hibernate.annotations.CreationTimestamp
import java.time.LocalDateTime

/**
 * JPA entity representing a game entry bookmarked on an authenticated user's wishlist.
 *
 * Maintains a many-to-one relationship with [User] and tracks the target game by its
 * unique [gameId]. Enforces a composite database-level unique constraint on `(user_id, game_id)`
 * to prevent duplicate entries for the same title on a single user wishlist.
 *
 * @property id Unique numeric identifier generated automatically by the database sequence.
 * @property user Owning [User] whose wishlist includes this entry (lazily loaded).
 * @property gameId Unique identifier of the bookmarked game title.
 * @property addedAt Timestamp recording when this game was added to the wishlist.
 */
@Entity
@Table(
    name = "wishlist_items",
    uniqueConstraints = [
        UniqueConstraint(columnNames = ["user_id", "game_id"])
    ]
)
class WishlistItem(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    val user: User,

    @Column(name = "game_id", nullable = false)
    val gameId: String,

    @CreationTimestamp
    @Column(name = "added_at", updatable = false)
    val addedAt: LocalDateTime? = null
) {
    /**
     * Compares equality based on persistent wishlist item identifier.
     *
     * @param other Object to compare with this instance.
     * @return `true` if both represent the same persisted wishlist record, `false` otherwise.
     */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WishlistItem) return false
        return id != 0L && id == other.id
    }

    /**
     * Generates a stable hash code based on the runtime entity class.
     *
     * @return Entity hash code.
     */
    override fun hashCode(): Int = javaClass.hashCode()

    /**
     * Returns a string representation of the wishlist item.
     *
     * The [user] association is intentionally omitted to avoid inadvertent lazy loading.
     *
     * @return Formatted string containing wishlist item identifier and gameId.
     */
    override fun toString(): String {
        return "WishlistItem(id=$id, gameId='$gameId')"
    }
}
