package com.treasure.treasurebackend.unit

import com.treasure.treasurebackend.dto.SteamAppResponse
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonObjectMapper
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SteamRequirementsDeserializerTest {

    private val objectMapper = jacksonObjectMapper()

    @Test
    fun `deserializes empty JSON array for pc_requirements as null`() {
        val json = """
            {
              "success": true,
              "data": {
                "name": "Sample Game",
                "detailed_description": null,
                "short_description": "Great game",
                "required_age": "0",
                "developers": ["Team Cherry"],
                "publishers": ["Team Cherry"],
                "header_image": "https://cdn.example/header.jpg",
                "screenshots": [],
                "movies": [],
                "pc_requirements": [],
                "mac_requirements": [],
                "linux_requirements": [],
                "release_date": { "date": "24 Feb, 2017" },
                "platforms": { "windows": true, "mac": false, "linux": false },
                "genres": [{ "description": "Indie" }]
              }
            }
        """.trimIndent()

        val response = objectMapper.readValue(json, SteamAppResponse::class.java)

        assertTrue(response.success)
        val data = assertNotNull(response.data)
        assertEquals("Sample Game", data.name)
        assertNull(data.pcRequirements)
        assertNull(data.macRequirements)
        assertNull(data.linuxRequirements)
    }

    @Test
    fun `deserializes object requirements with minimum and recommended fields`() {
        val json = """
            {
              "success": true,
              "data": {
                "name": "Cyberpunk 2077",
                "detailed_description": "Full desc",
                "short_description": "Short desc",
                "required_age": "18",
                "developers": ["CD PROJEKT RED"],
                "publishers": ["CD PROJEKT RED"],
                "header_image": "https://cdn.example/cp.jpg",
                "screenshots": null,
                "movies": null,
                "pc_requirements": {
                  "minimum": "<strong>OS:</strong> Windows 10",
                  "recommended": "<strong>OS:</strong> Windows 11"
                },
                "mac_requirements": [],
                "linux_requirements": {
                  "minimum": "<strong>OS:</strong> Ubuntu 22.04"
                },
                "release_date": null,
                "platforms": null,
                "genres": null
              }
            }
        """.trimIndent()

        val response = objectMapper.readValue(json, SteamAppResponse::class.java)
        val data = assertNotNull(response.data)

        val pcReqs = assertNotNull(data.pcRequirements)
        assertEquals("<strong>OS:</strong> Windows 10", pcReqs.minimum)
        assertEquals("<strong>OS:</strong> Windows 11", pcReqs.recommended)

        assertNull(data.macRequirements)

        val linuxReqs = assertNotNull(data.linuxRequirements)
        assertEquals("<strong>OS:</strong> Ubuntu 22.04", linuxReqs.minimum)
        assertNull(linuxReqs.recommended)
    }
}
