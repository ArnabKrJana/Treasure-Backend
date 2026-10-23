package com.treasure.treasurebackend.util

import jakarta.servlet.http.HttpServletRequest

/**
 * Extracts the Bearer access token string from the HTTP `Authorization` request header.
 *
 * Checks if the request contains an `Authorization` header prefixed with `"Bearer "`.
 * If present, strips the prefix and returns the clean token value; otherwise, returns
 * an empty string to ensure null-safe processing downstream.
 *
 * @receiver The [HttpServletRequest] originating from the client.
 * @return The extracted access token string, or an empty string `""` if absent or malformed.
 */
fun HttpServletRequest.extractAccessToken(): String {
    val authHeader = this.getHeader("Authorization")
    return if (authHeader != null && authHeader.startsWith("Bearer ")) {
        authHeader.substringAfter("Bearer ")
    } else {
        ""
    }
}
