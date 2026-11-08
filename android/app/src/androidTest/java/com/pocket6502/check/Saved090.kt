package com.pocket6502.check

import android.content.Context
import com.pocket6502.core.AppleSlots
import com.pocket6502.screenshots.TourError
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import java.io.File

/**
 * What 0.9.0 stored, made from what this build stored, where the app keeps
 * it: the app must read both. Call with the app closed, so nothing it has
 * in hand is written over them.
 */
object Saved090 {

    /**
     * Rewrites the saves [ids] (save states or the last session) as 0.9.0
     * kept them (src/test/resources/saves): no format version, D1, D2 and
     * the hard disk in fixed fields (`disk*`, `disk2*`, `hd*`) in place of
     * `media` (by slot), and the Apple's names for the shared fields.
     */
    fun rewriteSaves(context: Context, ids: Set<String>) {
        val prefs = context.getSharedPreferences(SAVES_PREFS, Context.MODE_PRIVATE)
        val saves = Json.parseToJsonElement(prefs.getString(SAVES_KEY, null) ?: throw TourError("no saves stored")).jsonArray
        fun JsonElement.chosen() = this is JsonObject && string("id") in ids
        val found = saves.count { it.chosen() }
        if (found != ids.size) throw TourError("only $found of the ${ids.size} saves are stored")
        val rewritten = JsonArray(saves.map { save -> if (save.chosen()) as090(save.jsonObject) else save })
        if (!prefs.edit().putString(SAVES_KEY, rewritten.toString()).commit()) throw TourError("the saves couldn't be written")
    }

    private fun as090(save: JsonObject): JsonObject {
        val media = save["media"] as? JsonObject ?: throw TourError("save ${save.string("id")} has no media")
        val drives = media.entries.flatMap { (slot, medium) ->
            val m = medium.jsonObject
            val prefix = DRIVE_PREFIXES[slot.toInt()] ?: throw TourError("0.9.0 had no drive for slot $slot")
            listOf("name", "uri", "hash", "path").map { field -> prefix + field.replaceFirstChar(Char::uppercase) to (m[field] ?: JsonNull) } +
                ("${prefix}WriteProtected" to (m["writeProtected"] ?: JsonPrimitive(false)))
        }
        val renamed = save.mapKeys { (key, _) -> NAMES_090[key] ?: key }
        return JsonObject(renamed - "formatVersion" - "media" + drives)
    }

    /**
     * Rewrites the library's check of [fileName] (which machine its contents
     * are for) as 0.9.0 kept it: `"iigsChecks": {name: {"s": size, "iigs": true}}`
     * in place of this build's `groupChecks`, and no format version, in each
     * folder's file that has it.
     */
    fun rewriteIigsCheck(context: Context, fileName: String) {
        val snapshots = File(context.filesDir, LIBRARY_DIR)
            .listFiles { f -> f.name.endsWith(".json") && !f.name.endsWith(".edits.json") }.orEmpty()
        var found = 0
        for (file in snapshots) {
            val json = Json.parseToJsonElement(file.readText()).jsonObject
            val checks = json["groupChecks"] as? JsonObject ?: continue
            val check = checks[fileName] as? JsonObject ?: continue
            val old = buildJsonObject {
                put("s", check.getValue("s").jsonPrimitive.long)
                put("iigs", "g" in check)
            }
            val iigsChecks = (json["iigsChecks"] as? JsonObject ?: JsonObject(emptyMap())) + (fileName to old)
            val rewritten = JsonObject(
                json - "schemaVersion" + ("groupChecks" to JsonObject(checks - fileName)) + ("iigsChecks" to JsonObject(iigsChecks))
            )
            file.writeText(rewritten.toString())
            found++
        }
        if (found == 0) throw TourError("no folder of the library has a check of $fileName")
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    /** Where GameBookmarkManager keeps the saves, then as now. */
    private const val SAVES_PREFS = "game_bookmarks"
    private const val SAVES_KEY = "bookmarks"
    /** Where LibraryStore keeps each folder's file list and checks. */
    private const val LIBRARY_DIR = "disk_library"

    /** This build's names for fields 0.9.0 kept under the Apple's. */
    private val NAMES_090 = mapOf(
        "modelId" to "appleModelId",
        "soundCardVolume" to "mockingboardVolume",
        "romChoice" to "iigsRom"
    )

    private val DRIVE_PREFIXES = mapOf(
        AppleSlots.D1.id.number to "disk",
        AppleSlots.D2.id.number to "disk2",
        AppleSlots.HD.id.number to "hd"
    )
}
