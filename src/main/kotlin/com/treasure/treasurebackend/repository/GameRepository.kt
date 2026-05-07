package com.treasure.treasurebackend.repository

import com.treasure.treasurebackend.entity.GameEntity
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface GameRepository : JpaRepository<GameEntity, String> {

    // This completely replaces your Room @Query("SELECT * FROM deals WHERE category = :category")
    // Spring Boot automatically translates this method name into a paginated SQL query!
    fun findByCategoryOrderByExpectedReleaseDateDesc(
        category: String,
        pageable: Pageable
    ): Page<GameEntity>

    // For checking if a game needs enrichment
    fun findByIdAndLastEnrichedAtIsNotNull(id: String): GameEntity?
}
/*
By just passing PageRequest.of(page, size) from your Controller into this method,
 Spring Boot automatically adds LIMIT and OFFSET to the PostgreSQL query, giving
 your Android RemoteMediator exactly what it expects.
 */