package com.treasure.treasurebackend.dto

import org.springframework.boot.jackson.JacksonComponent
import tools.jackson.core.JsonParser
import tools.jackson.databind.DeserializationContext
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ValueDeserializer

/**
 * Custom Jackson 3 deserializer for handling polymorphic and inconsistent Steam hardware requirement payloads.
 *
 * Intercepts empty JSON arrays (`[]`) returned by the Steam Web API when platform specifications
 * are missing, converting them to `null` to prevent JSON parsing exceptions.
 */
@JacksonComponent
class SteamRequirementsDeserializer : ValueDeserializer<SteamRequirementsDto>() {

    /**
     * Deserializes a [JsonNode] into a [SteamRequirementsDto], returning null if the node represents an array.
     *
     * @param jsonParser The Jackson [JsonParser] providing tokenized JSON input.
     * @param ctxt The deserialization context.
     * @return [SteamRequirementsDto] with parsed minimum and recommended strings, or null if an array was encountered.
     */
    override fun deserialize(jsonParser: JsonParser, ctxt: DeserializationContext): SteamRequirementsDto? {
        val node = jsonParser.readValueAsTree<JsonNode>()

        if (node.isArray) {
            return null
        }

        val minimum = node["minimum"]?.stringValue()
        val recommended = node["recommended"]?.stringValue()

        return SteamRequirementsDto(minimum, recommended)
    }
}
