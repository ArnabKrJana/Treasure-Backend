package com.treasure.treasurebackend.service

import com.treasure.treasurebackend.dto.AuthResponse
import com.treasure.treasurebackend.dto.DriveAccessResponse
import com.treasure.treasurebackend.entity.User

interface AuthService {
    fun loginWithGoogle(idTokenString: String): AuthResponse
    fun refreshSession(oldRefreshToken: String,oldAccessToken: String?): AuthResponse
    fun logout(refreshToken: String, accessToken: String)
    fun deleteAccount(user: User, accessToken: String)
    fun linkGoogleDrive(user: User, serverAuthCode: String): DriveAccessResponse
}