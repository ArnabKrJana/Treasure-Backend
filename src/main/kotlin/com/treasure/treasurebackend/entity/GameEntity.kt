package com.treasure.treasurebackend.entity

import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import jakarta.persistence.*
import org.hibernate.proxy.HibernateProxy
import java.time.Instant

@Entity
@Table(name = "games")
data class GameEntity(
    @Id
    val id: String, // The ITAD UUID or the IGDB ID

    // ==========================================
    // 1. BASIC DATA (Populated for the Home Screen)
    // ==========================================
    val title: String,
    val thumbnail: String?,

    // ITAD Deals Data
    val primaryStore: String?,
    val originalPrice: Double?,
    val currentPrice: Double?,
    val discountPercent: Int?,

    // Steam Review Data (MISSING ADDED)
    val upVotes: String?,
    val upVoteColor: String?,

    // IGDB Anticipated Data
    val expectedReleaseDate: Long?, // Unix timestamp for sorting upcoming games
    val hypeScore: Int?,

    // ==========================================
    // 2. ENRICHED DATA (Populated ONLY on Detail Click)
    // ==========================================
    @Column(columnDefinition = "TEXT")
    val description: String?,

    val developer: String?,
    val publisher: String?,

    // Additional Metadata (MISSING ADDED)
    val franchise: String?,
    val releaseDate: String?, // Formatted string from Steam (e.g., "21 May, 2024")
    val maturityRating: String?, // e.g., "Mature 17+"

    val trailerUrl: String?,

    // --- JSONB Columns (Replacing Room TypeConverters) ---

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    val screenshots: List<String>?,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    val genres: List<String>?,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    val platforms: List<String>?,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    val systemRequirements: List<SystemRequirement>?,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    val otherStores: List<StoreDeal>?,

    // ==========================================
    // 3. CACHE METADATA
    // ==========================================
    val category: String, // e.g., "HOT_DEALS", "ANTICIPATED", "RECENT"

    // If this is null, we know we haven't fetched the details yet!
    val lastEnrichedAt: Instant? = null
) {
    final override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null) return false
        val oEffectiveClass =
            if (other is HibernateProxy) other.hibernateLazyInitializer.persistentClass else other.javaClass
        val thisEffectiveClass =
            if (this is HibernateProxy) this.hibernateLazyInitializer.persistentClass else this.javaClass
        if (thisEffectiveClass != oEffectiveClass) return false
        other as GameEntity

        return id == other.id
    }

    final override fun hashCode(): Int =
        if (this is HibernateProxy) this.hibernateLazyInitializer.persistentClass.hashCode() else javaClass.hashCode()

    @Override
    override fun toString(): String {
        return this::class.simpleName + "(" +
                "id = $id)"
    }
}

// Auxiliary classes stored inside the JSONB columns
data class SystemRequirement(
    val specName: String, // MATCHES ANDROID
    val specValue: String, // MATCHES ANDROID
    val type: String // "MINIMUM" or "MAXIMUM" (Maps to Android's RequirementType Enum)
)

data class StoreDeal(
    val storeName: String,
    val dealUrl: String,
    val originalPrice: Double,
    val currentPrice: Double
)