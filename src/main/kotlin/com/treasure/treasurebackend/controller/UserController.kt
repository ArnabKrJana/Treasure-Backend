package com.treasure.treasurebackend.controller

import com.treasure.treasurebackend.dto.MessageResponse
import com.treasure.treasurebackend.entity.User
import com.treasure.treasurebackend.service.AuthService
import com.treasure.treasurebackend.service.impl.AuthServiceImpl
import com.treasure.treasurebackend.util.extractAccessToken
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/users")
class UserController(
    private val authService: AuthService
) {

    @DeleteMapping("/me")
    fun deleteMyAccount(
        @AuthenticationPrincipal user: User,
        httpRequest: HttpServletRequest
    ): ResponseEntity<MessageResponse> {

        val accessToken = httpRequest.extractAccessToken()
        authService.deleteAccount(user, accessToken)

        return ResponseEntity.ok(MessageResponse("Account successfully deleted"))
    }

}