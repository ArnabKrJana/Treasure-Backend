package com.treasure.treasurebackend.dto

import tools.jackson.core.JsonParser
import tools.jackson.databind.DeserializationContext
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ValueDeserializer
import org.springframework.boot.jackson.JacksonComponent

@JacksonComponent
class SteamRequirementsDeserializer : ValueDeserializer<SteamRequirementsDto>() {

    override fun deserialize(jsonParser: JsonParser, ctxt: DeserializationContext): SteamRequirementsDto? {
        val node = jsonParser.readValueAsTree<JsonNode>()

        // 1. If Steam sends an empty array [], return null (Fixes the Steam API quirk)
        if (node.isArray) {
            return null
        }

        // 2. Otherwise, parse it as a normal Object
        // In Jackson 3, we use stringValue() instead of asText()
        val minimum = node["minimum"]?.stringValue()
        val recommended = node["recommended"]?.stringValue()

        return SteamRequirementsDto(minimum, recommended)
    }
}