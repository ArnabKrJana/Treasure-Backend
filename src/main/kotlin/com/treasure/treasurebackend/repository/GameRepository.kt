package com.treasure.treasurebackend.repository

import com.treasure.treasurebackend.entity.GameEntity
import jakarta.transaction.Transactional
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository

@Repository
interface GameRepository : JpaRepository<GameEntity, String> {

    fun findByCategory(category: String, pageable: Pageable): Page<GameEntity>

    // This completely replaces your Room @Query("SELECT * FROM deals WHERE category = :category")
    // Spring Boot automatically translates this method name into a paginated SQL query!
    fun findByCategoryOrderByExpectedReleaseDateDesc(
        category: String,
        pageable: Pageable
    ): Page<GameEntity>

    // For checking if a game needs enrichment
    fun findByIdAndLastEnrichedAtIsNotNull(id: String): GameEntity?


    @Modifying
    @Transactional
    @Query("DELETE FROM GameEntity g WHERE g.category = :category")
    fun deleteByCategory(category: String)
}
/*
By just passing PageRequest.of(page, size) from your Controller into this method,
 Spring Boot automatically adds LIMIT and OFFSET to the PostgreSQL query, giving
 your Android RemoteMediator exactly what it expects.
 */