package com.treasure.treasurebackend.entity

import com.treasure.treasurebackend.util.DealCategory
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import jakarta.persistence.*
import org.hibernate.proxy.HibernateProxy
import java.time.Instant

/**
 * Core JPA entity representing a video game title in the Treasure catalog.
 *
 * Persists comprehensive game details including pricing, metadata, release schedules,
 * dynamic categories, media assets, hardware specifications, and retailer deals. Complex
 * collections such as screenshots, platforms, system specifications, and secondary store listings
 * are mapped to PostgreSQL JSONB columns using Hibernate's [JdbcTypeCode] for efficient querying.
 *
 * Implements proxy-safe [equals] and [hashCode] to ensure proper identity equality across
 * Hibernate persistence contexts and lazy-loading proxies.
 *
 * @property id Unique game identifier, typically corresponding to external catalog identifiers.
 * @property title Primary display name of the video game.
 * @property thumbnail URL pointing to the game's promotional thumbnail or cover image.
 * @property primaryStore Identifier or name of the primary digital storefront (e.g., Steam).
 * @property originalPrice Original regular retail price (MSRP) before discounts.
 * @property currentPrice Current active selling or discounted price.
 * @property discountPercent Percentage markdown calculated between original and current price.
 * @property upVotes Aggregated user review sentiment or rating summary text.
 * @property upVoteColor Color coding indicator representing review sentiment for front-end rendering.
 * @property expectedReleaseDate Unix epoch millisecond timestamp representing projected release date.
 * @property hypeScore Popularity score or hype indicator calculated from community metrics.
 * @property description Detailed synopsis or store description text of the game.
 * @property developer Game development studio or individual creator name.
 * @property publisher Publishing entity responsible for commercial distribution.
 * @property franchise Intellectual property or overarching game franchise name.
 * @property releaseDate Formatted human-readable release date string.
 * @property maturityRating Content rating classification (e.g., ESRB or PEGI rating).
 * @property trailerUrl URL pointing to an official video trailer (e.g., YouTube embed).
 * @property screenshots List of high-resolution screenshot image URLs stored as JSONB.
 * @property genres List of associated game genre classifications stored as JSONB.
 * @property platforms List of supported operating systems and gaming platforms stored as JSONB.
 * @property systemRequirements Minimum and recommended PC hardware requirements stored as JSONB.
 * @property otherStores Comparison listings and discount deals available at competing digital stores stored as JSONB.
 * @property categories Dynamic curation categories and deal classifications assigned to this game.
 * @property lastEnrichedAt Timestamp indicating when metadata was last synchronized with third-party APIs.
 */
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

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "game_categories", joinColumns = [JoinColumn(name = "game_id")])
    @Enumerated(EnumType.STRING)
    @Column(name = "category")
    var categories: MutableSet<DealCategory> = mutableSetOf(),

    var lastEnrichedAt: Instant? = null
) {
    /**
     * Determines entity equality based on database identifier identity, safely unwrapping Hibernate proxies.
     *
     * @param other The object to compare with this entity.
     * @return `true` if the entities represent the same persistent record, `false` otherwise.
     */
    final override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null) return false
        val oEffectiveClass = if (other is HibernateProxy) other.hibernateLazyInitializer.persistentClass else other.javaClass
        val thisEffectiveClass = if (this is HibernateProxy) this.hibernateLazyInitializer.persistentClass else this.javaClass
        if (thisEffectiveClass != oEffectiveClass) return false
        other as GameEntity
        return id == other.id
    }

    /**
     * Returns a consistent hash code based on the underlying persistent entity class.
     *
     * @return Hash code integer for this entity.
     */
    final override fun hashCode(): Int =
        if (this is HibernateProxy) this.hibernateLazyInitializer.persistentClass.hashCode() else javaClass.hashCode()
}

/**
 * Data transfer and persistence model representing a specific hardware requirement specification for a game.
 *
 * Includes default parameter values to supply a no-argument constructor for Jackson deserialization.
 *
 * @property specName Hardware specification category (e.g., "OS", "Processor", "Memory", "Graphics", "Storage").
 * @property specValue Hardware specification requirements or details (e.g., "Windows 10 64-bit", "16 GB RAM").
 * @property type Requirement tier classification, typically "minimum" or "recommended".
 */
data class SystemRequirement(
    val specName: String = "",
    val specValue: String = "",
    val type: String = ""
)

/**
 * Data transfer and persistence model representing a pricing deal or listing from an external digital store.
 *
 * Includes default parameter values to supply a no-argument constructor for Jackson deserialization.
 *
 * @property storeName Display name of the digital storefront (e.g., "Steam", "GOG", "Epic Games Store").
 * @property dealUrl Direct purchase or promotional link leading to the game's store page.
 * @property originalPrice Base retail price listed at this specific storefront.
 * @property currentPrice Active discounted or promotional price currently available at this storefront.
 */
data class StoreDeal(
    val storeName: String = "",
    val dealUrl: String = "",
    val originalPrice: Double = 0.0,
    val currentPrice: Double = 0.0
)
