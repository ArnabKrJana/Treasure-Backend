package com.treasure.treasurebackend.exception

import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class GlobalExceptionHandler {

    /**
     * Catches business logic errors thrown by our Services
     * (e.g., "Invalid Google ID Token" or "Banned User")
     */
    @ExceptionHandler(value = [IllegalArgumentException::class, IllegalStateException::class])
    fun handleAuthExceptions(e: RuntimeException): ResponseEntity<Map<String, String>> {
        return ResponseEntity
            .status(HttpStatus.UNAUTHORIZED)
            .body(mapOf("error" to (e.message ?: "Authentication failed")))
    }

    /**
     * Catches @Valid failures from DTOs.
     * If Android sends a blank ID token, this formats a clean error message.
     */
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidationExceptions(ex: MethodArgumentNotValidException): ResponseEntity<Map<String, Any>> {
        val errors = mutableMapOf<String, String>()

        // Loops through all the failed validation rules and collects the messages
        ex.bindingResult.fieldErrors.forEach { error ->
            errors[error.field] = error.defaultMessage ?: "Invalid value"
        }

        // Example Output: { "error": "Validation Failed", "details": { "idToken": "idToken cannot be empty" } }
        val response = mapOf(
            "error" to "Validation Failed",
            "details" to errors
        )

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response)
    }

    /**
     * Ultimate Fallback: Catches absolute crashes (NullPointers, Database down, etc.)
     * Prevents the server from sending raw Java stack traces to the Android App.
     */
    @ExceptionHandler(Exception::class)
    fun handleGenericException(e: Exception): ResponseEntity<Map<String, String>> {
        // In a real production app, you would log 'e.message' to a server file here
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(mapOf("error" to "An unexpected internal server error occurred"))
    }
}