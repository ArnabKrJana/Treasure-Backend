package com.treasure.treasurebackend.service

interface TwitchTokenService {
    fun getValidAccessToken(): String

}