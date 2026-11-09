package com.pocket6502.core

import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.saves.BookmarkCodec
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** Pocket6502's saves ([BookmarkCodec]), with the upgrades that know the Apple's old fields. */
object AppleSaves {
    /**
     * 0 → 1. Saves up to 0.9.0 kept D1, D2 and the hard disk in fixed fields
     * (`disk*`, `disk2*`, `hd*`); they become [AppleSlots]' `media`. The
     * builds between A7 and R1 wrote `media` with no version: those pass
     * through as they are.
     */
    private val DrivesAsMedia = FormatUpgrade(from = BookmarkCodec.UNVERSIONED) { save ->
        if ("media" in save) return@FormatUpgrade save
        val media = listOfNotNull(
            save.legacyMedium(AppleSlots.D1.id, "disk"),
            save.legacyMedium(AppleSlots.D2.id, "disk2"),
            save.legacyMedium(AppleSlots.HD.id, "hd")
        )
        val legacyKeys = LEGACY_DRIVES.flatMap { prefix -> LEGACY_FIELDS.map { prefix + it } }.toSet()
        JsonObject(save.filterKeys { it !in legacyKeys } + ("media" to JsonArray(media)))
    }

    /** 1 → 2. The model, the Mockingboard's volume and the IIgs ROM, under the shared names. */
    private val SharedNames = FormatUpgrade(from = 1) { save ->
        JsonObject(save.mapKeys { (key, _) -> RENAMED[key] ?: key })
    }

    /** After the steps it runs: an object's properties are set in order. */
    val codec = BookmarkCodec(listOf(DrivesAsMedia, SharedNames))

    private val RENAMED = mapOf(
        "appleModelId" to "modelId",
        "mockingboardVolume" to "soundCardVolume",
        "iigsRom" to "romChoice"
    )

    private val LEGACY_DRIVES = listOf("disk", "disk2", "hd")
    private val LEGACY_FIELDS = listOf("Name", "Uri", "Hash", "Path", "WriteProtected")

    /** [slot]'s fields under [prefix] ("disk2Uri", "disk2Name" …) as a medium; null when it held nothing. */
    private fun JsonObject.legacyMedium(slot: SlotId, prefix: String): JsonObject? {
        val name = string("${prefix}Name")?.ifEmpty { null }
        val uri = string("${prefix}Uri")?.ifEmpty { null }
        val hash = string("${prefix}Hash")
        if (name == null && uri == null && hash == null) return null
        return JsonObject(mapOf(
            "slot" to JsonPrimitive(slot.number),
            "name" to JsonPrimitive(name),
            "uri" to JsonPrimitive(uri),
            "hash" to JsonPrimitive(hash),
            "path" to JsonPrimitive(string("${prefix}Path")),
            "writeProtected" to JsonPrimitive(this["${prefix}WriteProtected"].boolean())
        ))
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonElement?.boolean(): Boolean = (this as? JsonPrimitive)?.booleanOrNull ?: false
}
