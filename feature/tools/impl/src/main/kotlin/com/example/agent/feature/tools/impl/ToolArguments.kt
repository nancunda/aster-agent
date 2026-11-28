package com.example.agent.feature.tools.impl

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

/** Invalid or unsafe tool arguments. Messages are safe to return to the model. */
internal class ToolArgumentException(
    message: String,
) : Exception(message)

/**
 * Typed, strict reader for the untrusted JSON produced by the model.
 *
 * Unknown fields are rejected so a malformed call cannot silently smuggle extra data into a tool.
 */
internal class ToolArguments private constructor(
    private val toolName: String,
    private val values: JsonObject,
) {
    private val invalidPrefix: String = "Invalid arguments for $toolName: "

    fun requiredString(
        name: String,
        maxLength: Int,
    ): String = string(name = name, required = true, maxLength = maxLength, default = "")!!

    fun optionalString(
        name: String,
        maxLength: Int,
        default: String = "",
    ): String = string(name = name, required = false, maxLength = maxLength, default = default)!!

    fun requiredInt(
        name: String,
        min: Int,
        max: Int,
    ): Int = int(name = name, required = true, min = min, max = max, default = min)!!

    fun optionalInt(
        name: String,
        min: Int,
        max: Int,
        default: Int,
    ): Int = int(name = name, required = false, min = min, max = max, default = default)!!

    fun optionalBoolean(
        name: String,
        default: Boolean,
    ): Boolean {
        val element = values[name] ?: return default
        val primitive = element as? JsonPrimitive
        if (primitive == null || primitive.isString) {
            throw invalid("$name must be a boolean")
        }
        return primitive.booleanOrNull ?: throw invalid("$name must be a boolean")
    }

    fun optionalStringList(
        name: String,
        maxItems: Int,
        maxItemLength: Int,
    ): List<String> {
        val element = values[name] ?: return emptyList()
        val array = element as? JsonArray ?: throw invalid("$name must be an array of strings")
        if (array.size > maxItems) {
            throw invalid("$name must contain at most $maxItems items")
        }
        return array.mapIndexed { index, item ->
            val primitive = item as? JsonPrimitive
            if (primitive == null || !primitive.isString) {
                throw invalid("$name[$index] must be a string")
            }
            val value = primitive.content
            if (value.length > maxItemLength) {
                throw invalid("$name[$index] must be at most $maxItemLength characters")
            }
            value
        }
    }

    private fun string(
        name: String,
        required: Boolean,
        maxLength: Int,
        default: String,
    ): String? {
        val element = values[name]
        if (element == null) {
            if (required) throw invalid("missing required field '$name'")
            return default
        }
        val primitive = element as? JsonPrimitive
        if (primitive == null || !primitive.isString) {
            throw invalid("$name must be a string")
        }
        val value = primitive.content
        if (value.length > maxLength) {
            throw invalid("$name must be at most $maxLength characters")
        }
        return value
    }

    private fun int(
        name: String,
        required: Boolean,
        min: Int,
        max: Int,
        default: Int,
    ): Int? {
        val element = values[name]
        if (element == null) {
            if (required) throw invalid("missing required field '$name'")
            return default
        }
        val primitive = element as? JsonPrimitive
        if (primitive == null || primitive.isString) {
            throw invalid("$name must be an integer between $min and $max")
        }
        val value = primitive.intOrNull ?: throw invalid("$name must be an integer between $min and $max")
        if (value !in min..max) {
            throw invalid("$name must be an integer between $min and $max")
        }
        return value
    }

    private fun invalid(detail: String): ToolArgumentException = ToolArgumentException(invalidPrefix + detail)

    companion object {
        /** Hard cap on the raw model-provided JSON, before any per-field limits apply. */
        const val MAX_ARGUMENTS_JSON_CHARS: Int = 1_000_000
        private const val MAX_UNKNOWN_FIELDS = 10
        private const val MAX_FIELD_NAME_CHARS = 40

        private val json = Json { ignoreUnknownKeys = false }

        fun parse(
            toolName: String,
            argumentsJson: String,
            allowedFields: Set<String>,
        ): ToolArguments {
            if (argumentsJson.length > MAX_ARGUMENTS_JSON_CHARS) {
                throw ToolArgumentException(
                    "Invalid arguments for $toolName: arguments JSON exceeds " +
                        "$MAX_ARGUMENTS_JSON_CHARS characters",
                )
            }
            val element: JsonElement =
                runCatching { json.parseToJsonElement(argumentsJson) }
                    .getOrElse {
                        throw ToolArgumentException("Invalid arguments for $toolName: malformed JSON")
                    }
            val objectValue =
                element as? JsonObject
                    ?: throw ToolArgumentException(
                        "Invalid arguments for $toolName: expected a JSON object",
                    )
            val unknown = objectValue.keys - allowedFields
            if (unknown.isNotEmpty()) {
                val names =
                    unknown
                        .sorted()
                        .take(MAX_UNKNOWN_FIELDS)
                        .joinToString(", ") { it.take(MAX_FIELD_NAME_CHARS) }
                throw ToolArgumentException(
                    "Invalid arguments for $toolName: unexpected field(s): $names",
                )
            }
            return ToolArguments(toolName, objectValue)
        }
    }
}
