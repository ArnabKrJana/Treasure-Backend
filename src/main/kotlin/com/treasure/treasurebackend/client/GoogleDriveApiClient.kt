package com.treasure.treasurebackend.client

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.service.annotation.PostExchange

interface GoogleDriveApiClient {
    @PostExchange("/upload/drive/v3/files?uploadType=media")
    fun uploadImage(
        @RequestHeader("Authorization") authHeader: String,
        @RequestHeader("Content-Type") contentType: String,
        @RequestBody imageBytes: ByteArray
    ): ResponseEntity<Void>
}