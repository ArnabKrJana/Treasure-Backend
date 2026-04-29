package com.treasure.treasurebackend.repository

import com.treasure.treasurebackend.entity.RefreshToken
import com.treasure.treasurebackend.entity.User
import org.springframework.data.jpa.repository.JpaRepository

interface RefreshTokenRepository : JpaRepository<RefreshToken, Long> {
    // To check if the hashed token the user sent exists in the database
    fun findByToken(token: String): RefreshToken?

    // Used when a user logs out (deletes their specific token)
    fun deleteByToken(token: String)

    // Used when an Admin BANS a user (forces logout on all devices)
    fun deleteByUser(user: User)
}
