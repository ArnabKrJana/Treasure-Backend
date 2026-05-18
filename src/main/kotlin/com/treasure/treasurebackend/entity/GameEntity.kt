package com.treasure.treasurebackend.entity

import com.treasure.treasurebackend.util.DealCategory
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import jakarta.persistence.*
import org.hibernate.proxy.HibernateProxy
import java.time.Instant

@Entity
@Table(name = "games")
data class GameEntity(
    @Id
    val id: String,

    val title: String,
    val thumbnail: String?,
    val primaryStore: String?,
    val originalPrice: Double?,
    val currentPrice: Double?,
    val discountPercent: Int?,
    val upVotes: String?,
    val upVoteColor: String?,
    val expectedReleaseDate: Long?,
    val hypeScore: Int?,

    @Column(columnDefinition = "TEXT")
    var description: String?,
    var developer: String?,
    var publisher: String?,
    var franchise: String?,
    var releaseDate: String?,
    var maturityRating: String?,
    var trailerUrl: String?,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    var screenshots: List<String>?,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    var genres: List<String>?,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    val platforms: List<String>?,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    var systemRequirements: List<SystemRequirement>?,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    var otherStores: List<StoreDeal>?,

    // --- THE MAGIC TAG SET ---
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "game_categories", joinColumns = [JoinColumn(name = "game_id")])
    @Enumerated(EnumType.STRING)
    @Column(name = "category")
    var categories: MutableSet<DealCategory> = mutableSetOf(),

    var lastEnrichedAt: Instant? = null
) {
    final override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null) return false
        val oEffectiveClass = if (other is HibernateProxy) other.hibernateLazyInitializer.persistentClass else other.javaClass
        val thisEffectiveClass = if (this is HibernateProxy) this.hibernateLazyInitializer.persistentClass else this.javaClass
        if (thisEffectiveClass != oEffectiveClass) return false
        other as GameEntity
        return id == other.id
    }

    final override fun hashCode(): Int =
        if (this is HibernateProxy) this.hibernateLazyInitializer.persistentClass.hashCode() else javaClass.hashCode()
}

// Add default values to generate a no-args constructor for Jackson
data class SystemRequirement(
    val specName: String = "",
    val specValue: String = "",
    val type: String = ""
)

data class StoreDeal(
    val storeName: String = "",
    val dealUrl: String = "",
    val originalPrice: Double = 0.0,
    val currentPrice: Double = 0.0
)