package com.treasure.treasurebackend.exception

import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.AccessDeniedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/**
 * Centralized REST API exception handler for the Treasure Backend application.
 *
 * Catches exceptions thrown by REST controllers, authentication filters, and domain services,
 * transforming them into standardized JSON error responses with appropriate HTTP status codes.
 * Prevents internal stack trace leakage to client applications.
 */
@RestControllerAdvice
class GlobalExceptionHandler {

    /**
     * Handles business logic, authentication, and state validation exceptions.
     *
     * Intercepts [IllegalArgumentException] and [IllegalStateException] thrown by domain services
     * (e.g., invalid Google ID tokens, expired sessions, or banned user account actions),
     * returning an HTTP 401 Unauthorized status with a descriptive error message.
     *
     * @param e The caught [RuntimeException].
     * @return [ResponseEntity] containing a JSON map with the error description.
     */
    @ExceptionHandler(value = [IllegalArgumentException::class, IllegalStateException::class])
    fun handleAuthExceptions(e: RuntimeException): ResponseEntity<Map<String, String>> {
        return ResponseEntity
            .status(HttpStatus.UNAUTHORIZED)
            .body(mapOf("error" to (e.message ?: "Authentication failed")))
    }

    /**
     * Handles validation constraint violations on request payloads annotated with `@Valid`.
     *
     * Extracts field-level validation errors from the [MethodArgumentNotValidException] binding result,
     * aggregating them into a structured key-value map for client inspection.
     *
     * @param ex The validation exception containing binding errors.
     * @return [ResponseEntity] with HTTP 400 Bad Request containing validation error details.
     */
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidationExceptions(ex: MethodArgumentNotValidException): ResponseEntity<Map<String, Any>> {
        val errors = mutableMapOf<String, String>()

        ex.bindingResult.fieldErrors.forEach { error ->
            errors[error.field] = error.defaultMessage ?: "Invalid value"
        }

        val response = mapOf(
            "error" to "Validation Failed",
            "details" to errors
        )

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response)
    }

    /**
     * Handles Spring Security authorization failures (e.g., `@PreAuthorize` denials).
     *
     * Prevents the catch-all [Exception] handler from masking authorization denials as HTTP 500,
     * returning HTTP 403 Forbidden with a sanitized JSON error body instead.
     *
     * @param e The caught [AccessDeniedException].
     * @return [ResponseEntity] with HTTP 403 Forbidden.
     */
    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDeniedException(e: AccessDeniedException): ResponseEntity<Map<String, String>> {
        return ResponseEntity
            .status(HttpStatus.FORBIDDEN)
            .body(mapOf("error" to "Access denied"))
    }

    /**
     * Fallback exception handler for unexpected, unhandled exceptions across the application.
     *
     * Logs the full stack trace server-side for debugging and diagnostics, while returning a generic,
     * sanitized error response with HTTP 500 Internal Server Error to avoid leaking backend internals.
     *
     * @param e The uncaught [Exception].
     * @return [ResponseEntity] with HTTP 500 Internal Server Error and generic message.
     */
    @ExceptionHandler(Exception::class)
    fun handleGenericException(e: Exception): ResponseEntity<Map<String, String>> {
        e.printStackTrace()

        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(mapOf("error" to "An unexpected internal server error occurred"))
    }
}
