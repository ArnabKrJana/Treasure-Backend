package com.treasure.treasurebackend.client

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.service.annotation.PostExchange

/**
 * Declarative HTTP interface for the Google Drive v3 REST API.
 *
 * Utilizes Spring 6 HTTP interface annotations to upload binary media files directly
 * into authenticated users' Google Drive accounts.
 */
interface GoogleDriveApiClient {

    /**
     * Uploads a raw binary image payload to the authenticated user's Google Drive storage.
     *
     * @param authHeader Bearer authorization header containing the active Google access token.
     * @param contentType MIME type of the uploaded file (e.g., `"image/jpeg"`).
     * @param imageBytes The raw image file byte array to upload.
     * @return [ResponseEntity] with empty body and HTTP 200/201 status upon successful upload.
     */
    @PostExchange("/upload/drive/v3/files?uploadType=media")
    fun uploadImage(
        @RequestHeader("Authorization") authHeader: String,
        @RequestHeader("Content-Type") contentType: String,
        @RequestBody imageBytes: ByteArray
    ): ResponseEntity<Void>
}
