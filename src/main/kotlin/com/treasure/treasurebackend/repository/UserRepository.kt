package com.treasure.treasurebackend.repository

import com.treasure.treasurebackend.entity.User
import org.springframework.data.jpa.repository.JpaRepository

interface UserRepository : JpaRepository<User, Long> {
    // Primary OAuth2 check (Immutable Google ID)
    fun findByProviderId(providerId: String): User?

    // Fallback check or for future email/password logins
    fun findByEmail(email: String): User?

    // Ultra-fast boolean check without downloading the whole row
    fun existsByEmail(email: String): Boolean
    // totalUsers

    //findById
}