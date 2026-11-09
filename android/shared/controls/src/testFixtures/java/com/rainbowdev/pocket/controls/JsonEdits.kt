package com.rainbowdev.pocket.controls

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** This object with [key] set to [value]: a file another app or version wrote. */
internal fun JsonObject.with(key: String, value: JsonElement) = JsonObject(this + (key to value))

internal fun JsonObject.with(key: String, value: String) = with(key, JsonPrimitive(value))

internal fun JsonObject.with(key: String, value: Number) = with(key, JsonPrimitive(value))

internal fun JsonObject.without(key: String) = JsonObject(this - key)

/** The profile version an export was written at. */
internal val JsonObject.exportedProfileVersion: Int
    get() = getValue("profile").jsonObject.getValue("schemaVersion").jsonPrimitive.int
