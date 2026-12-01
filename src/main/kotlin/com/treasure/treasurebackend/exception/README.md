# Package `com.treasure.treasurebackend.exception`

## Overview

The `exception` package provides centralized, application-wide exception handling and error normalization for the **Treasure Backend** REST APIs.

Using Spring's `@RestControllerAdvice`, it intercepts exceptions thrown across all controller and service layers, mapping them to uniform JSON error structures with appropriate HTTP status codes, preventing server stack trace leaks to client applications.

---

## Files in Package

| File | Component | Key Responsibilities |
| :--- | :--- | :--- |
| [`GlobalExceptionHandler.kt`](file:///src/main/kotlin/com/treasure/treasurebackend/exception/GlobalExceptionHandler.kt) | `@RestControllerAdvice GlobalExceptionHandler` | Intercepts business logic exceptions, validation failures, and unhandled system errors, transforming them into structured JSON API responses. |

---

## Detailed Exception Handling Mechanics

### 1. Authentication & State Exceptions (`handleAuthExceptions`)
- **Exception Classes Handled**: `IllegalArgumentException`, `IllegalStateException`.
- **HTTP Status**: `401 Unauthorized` (`HttpStatus.UNAUTHORIZED`).
- **Response Format**:
  ```json
  {
    "error": "Invalid Google ID Token"
  }
  ```
- **Business Logic**: Captures domain-level auth failures such as invalid OAuth tokens, expired sessions, missing user credentials, or banned user access attempts without exposing internal exceptions.

### 2. DTO Validation Failures (`handleValidationExceptions`)
- **Exception Class Handled**: `MethodArgumentNotValidException` (thrown when request bodies annotated with `@Valid` fail validation constraints).
- **HTTP Status**: `400 Bad Request` (`HttpStatus.BAD_REQUEST`).
- **Response Format**:
  ```json
  {
    "error": "Validation Failed",
    "details": {
      "idToken": "idToken cannot be empty"
    }
  }
  ```
- **Business Logic**: Aggregates all field-level constraint violations from `BindingResult` into a structured dictionary mapping field names to specific rejection messages, aiding front-end client validation.

### 3. Spring Security Authorization Failures (`handleAccessDeniedException`)
- **Exception Class Handled**: `org.springframework.security.access.AccessDeniedException` (including `AuthorizationDeniedException` from `@PreAuthorize`).
- **HTTP Status**: `403 Forbidden` (`HttpStatus.FORBIDDEN`).
- **Response Format**:
  ```json
  {
    "error": "Access denied"
  }
  ```
- **Business Logic**: Explicitly intercepts method-level authorization failures so the catch-all `Exception` handler cannot mask them as HTTP `500 Internal Server Error`.

### 4. Uncaught / Generic System Failures (`handleGenericException`)
- **Exception Class Handled**: `java.lang.Exception` (catch-all).
- **HTTP Status**: `500 Internal Server Error` (`HttpStatus.INTERNAL_SERVER_ERROR`).
- **Response Format**:
  ```json
  {
    "error": "An unexpected internal server error occurred"
  }
  ```
- **Business Logic**: Logs the stack trace server-side for diagnostic tracing while returning a sanitized, opaque error response to clients, safeguarding backend architecture and sensitive environment details from exposure.
