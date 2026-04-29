package com.treasure.treasurebackend.entity

import jakarta.persistence.*
import org.hibernate.annotations.CreationTimestamp
import java.time.LocalDateTime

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
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WishlistItem) return false
        return id != 0L && id == other.id
    }

    override fun hashCode(): Int = javaClass.hashCode()

    // Omit 'user' from toString
    override fun toString(): String {
        return "WishlistItem(id=$id, gameId='$gameId')"
    }
}