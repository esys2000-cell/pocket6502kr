package com.rainbowdev.pocket.core.storage

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/** One step of a stored format's upgrade: from version [from] to the next, on its JSON. */
class FormatUpgrade(val from: Int, val upgrade: (JsonObject) -> JsonObject) {
    companion object {
        /** A step that converts nothing: the next version only added what older files can do without. */
        fun unchanged(from: Int) = FormatUpgrade(from) { it }

        /**
         * Several families' steps for one format, as one chain: the step from
         * a version runs each family's step from it, in the order [chains]
         * come. Each family's step changes only what that family wrote.
         */
        fun combined(chains: List<List<FormatUpgrade>>): List<FormatUpgrade> =
            chains.flatten().groupBy { it.from }.map { (from, steps) ->
                steps.singleOrNull() ?: FormatUpgrade(from) { json -> steps.fold(json) { j, step -> step.upgrade(j) } }
            }
    }
}

/**
 * A stored JSON format with a version number: [T] as it's written at
 * [current] (under [versionKey]), and read back from any version its
 * [upgrades] reach. An older file is upgraded a step at a time before it's
 * decoded, so decoding only ever sees the current format. The steps run
 * without a gap up to [current]; the first one's version is the oldest read.
 *
 * Reading throws [IllegalArgumentException] for a file it can't read,
 * with a message that says why.
 */
class VersionedFormat<T>(
    private val serializer: KSerializer<T>,
    val current: Int,
    upgrades: List<FormatUpgrade>,
    private val newer: Newer,
    /** What [current] files are called in messages ("custom profile schema"). */
    private val label: String,
    private val versionKey: String = "schemaVersion",
    /** The version of a file without [versionKey]; null: such a file isn't one of these. */
    private val unversioned: Int? = null,
    private val json: Json = StoredJson.format
) {
    /** What reading a file newer than [current] does. */
    sealed interface Newer {
        /** It's read as far as this version understands it, and never written over ([mayWriteOver]). */
        data object ReadKnown : Newer

        /** It isn't read: [message] says why. */
        data class Refused(val message: String) : Newer
    }

    private val steps: Map<Int, FormatUpgrade> = upgrades.associateBy { it.from }

    /** The oldest version read. */
    val oldest: Int = steps.keys.minOrNull() ?: current

    init {
        require(steps.size == upgrades.size) { "two upgrades from the same version" }
        require(steps.keys == (oldest until current).toSet()) { "the upgrades don't run from $oldest to $current without a gap" }
    }

    /** [value] as stored at [version] (a lower one when an older app can read it that way). */
    fun encode(value: T, version: Int = current): JsonObject {
        require(version in oldest..current) { "can't write $label $version" }
        return JsonObject(json.encodeToJsonElement(serializer, value).jsonObject + (versionKey to JsonPrimitive(version)))
    }

    fun encodeToString(value: T, version: Int = current): String = encode(value, version).toString()

    /** The [T] [stored] holds, upgraded to [current]. */
    fun decode(stored: JsonObject): T {
        val version = versionOf(stored)
        if (version > current) when (newer) {
            Newer.ReadKnown -> return json.decodeFromJsonElement(serializer, JsonObject(stored - versionKey))
            is Newer.Refused -> throw IllegalArgumentException(newer.message)
        }
        require(version >= oldest) { "Unsupported $label $version" }
        val upgraded = (version until current).fold(stored) { file, from -> steps.getValue(from).upgrade(file) }
        return json.decodeFromJsonElement(serializer, JsonObject(upgraded - versionKey))
    }

    fun decodeFromString(text: String): T = decode(json.parseToJsonElement(text).jsonObject)

    /** False for a file a newer app wrote: writing over it would lose what that one saved. */
    fun mayWriteOver(stored: JsonObject): Boolean = versionOf(stored) <= current

    /** [stored]'s version; throws for one without it when such a file isn't one of these. */
    fun versionOf(stored: JsonObject): Int {
        val key = stored[versionKey] ?: return unversioned ?: throw IllegalArgumentException("$label is missing $versionKey")
        return (key as? JsonPrimitive)?.intOrNull ?: throw IllegalArgumentException("$label has no number for $versionKey")
    }
}
