package com.treasure.treasurebackend.util

import jakarta.servlet.http.HttpServletRequest

fun HttpServletRequest.extractAccessToken(): String {
    val authHeader = this.getHeader("Authorization")
    return if (authHeader != null && authHeader.startsWith("Bearer ")) {
        authHeader.substringAfter("Bearer ")
    } else {
        ""
    }
}