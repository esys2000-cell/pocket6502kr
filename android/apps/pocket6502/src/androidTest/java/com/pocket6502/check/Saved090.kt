package com.pocket6502.check

import android.content.Context
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.core.AppleSlots
import com.pocket6502.apple.input.AppleKeyboardFamily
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
     * Rewrites the library's recognition of [fileName] (which machine its
     * contents are for) as 0.9.0 kept it: `"iigsChecks": {name: {"s": size,
     * "iigs": true}}` (true when the IIgs claimed it) in place of this
     * build's `recognitions`, and no format version, in each folder's file
     * that has it.
     */
    fun rewriteIigsCheck(context: Context, fileName: String) {
        val snapshots = File(context.filesDir, LIBRARY_DIR)
            .listFiles { f -> f.name.endsWith(".json") && !f.name.endsWith(".edits.json") }.orEmpty()
        var found = 0
        for (file in snapshots) {
            val json = Json.parseToJsonElement(file.readText()).jsonObject
            val recognitions = json["recognitions"] as? JsonObject ?: continue
            val recognition = recognitions[fileName] as? JsonObject ?: continue
            val claims = recognition["c"]?.jsonArray.orEmpty().map { it.jsonObject }
            val old = buildJsonObject {
                put("s", recognition.getValue("s").jsonPrimitive.long)
                put("iigs", claims.any { it["g"]?.jsonPrimitive?.content == AppleModel.IIGS_GROUP.id })
            }
            val iigsChecks = (json["iigsChecks"] as? JsonObject ?: JsonObject(emptyMap())) + (fileName to old)
            val rewritten = JsonObject(
                json - "schemaVersion" - "recognitions" + ("groupChecks" to JsonObject(emptyMap())) +
                    ("iigsChecks" to JsonObject(iigsChecks))
            )
            file.writeText(rewritten.toString())
            found++
        }
        if (found == 0) throw TourError("no folder of the library has a recognition of $fileName")
    }

    /**
     * [PROFILE] in the IIgs keyboard's profiles, as 0.9.0 kept it (in
     * format 3, which this build writes too): the file, to delete after.
     */
    fun writeProfile(context: Context): File {
        val family = File(File(context.filesDir, PROFILES_DIR), AppleKeyboardFamily.APPLE_IIGS.id.lowercase())
        return File(family.apply { mkdirs() }, "$PROFILE_ID.json").apply { writeText(PROFILE) }
    }

    /** [PROFILE]'s name in PROFILES. */
    const val PROFILE_NAME = "Sample v3 mouse"
    private const val PROFILE_ID = "sample-v3-mouse"

    /** A IIgs profile 0.9.0 saved: src/test/resources/custominput/profile-v3-mouse.json. */
    private val PROFILE = """
        {
          "schemaVersion": 3,
          "id": "sample-v3-mouse",
          "name": "Sample v3 mouse",
          "canvas": {
            "widthUnits": 12,
            "heightUnits": 32,
            "snapUnits": 0.25
          },
          "controls": [
            {
              "id": "left-pad",
              "type": "touchpad",
              "side": "left",
              "bounds": { "x": 0, "y": 4, "width": 12, "height": 28 }
            },
            {
              "id": "left-esc",
              "type": "key",
              "side": "left",
              "bounds": { "x": 0, "y": 0, "width": 4, "height": 3.5 },
              "text": "",
              "action": "ESC"
            },
            {
              "id": "right-click",
              "type": "mouse_button",
              "side": "right",
              "bounds": { "x": 0, "y": 8, "width": 12, "height": 16 }
            }
          ]
        }
""".trimIndent()

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    /** Where GameBookmarkManager keeps the saves, then as now. */
    private const val SAVES_PREFS = "game_bookmarks"
    private const val SAVES_KEY = "bookmarks"
    /** Where LibraryStore keeps each folder's file list and checks. */
    private const val LIBRARY_DIR = "disk_library"
    /** Where CustomInputProfileStore keeps each keyboard's profiles. */
    private const val PROFILES_DIR = "input_profiles"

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
