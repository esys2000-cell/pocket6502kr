package com.pocket6502.upgrade

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * What the upgrade seed (src/upgradeSeed) made in 0.9.0, for [UpgradeCheck]
 * to find in this build. Built into both: tools/build_upgrade_seed.sh copies
 * this file into 0.9.0's checks, so it uses org.json and Android only, none
 * of the app's own code.
 */
data class Seeded(
    /** Every setting stored: settings file → key → value, as SharedPreferences gives them. */
    val prefs: Map<String, Map<String, Any>>,
    /** Every file the app keeps (path under filesDir) → its SHA-256. */
    val files: Map<String, String>,
    val saves: List<Save>,
    val profiles: List<Profile>,
    /** The seed's own disks, put into the disk folder for the saves: [UpgradeCheck] takes them out. */
    val disks: List<String>,
    /** A word WORDS learned. */
    val word: String,
    /** The disk folder path of the disk whose card got a picture (SET AS PICTURE). */
    val picturedDisk: String,
    /** The IIgs game whose page chose a ROM, and the ROM ("01"). */
    val romMarkTitle: String,
    val romMark: String
) {
    /**
     * A save state, [what] it's of: [model] its machine (0.9.0's model id), [media]
     * each drive's disk by drive number (1 and 2: the disk drives; 7: the hard disk),
     * [rom] the IIgs ROM it records.
     */
    data class Save(val id: String, val what: String, val model: Int, val media: Map<Int, String>, val rom: String?)

    data class Profile(val family: String, val id: String, val name: String)

    /** The seed's settings, each off its default, so each is stored under its own key. */
    object Settings {
        const val SPEED_II = 200
        const val SPEED_IIGS = 286
        const val SPEAKER_VOLUME = 64
        const val SOUND_CARD_VOLUME = 37
        const val HAPTIC_STRENGTH = 23
        const val HAPTIC_LENGTH_MS = 21
        const val HINTS_SEEN = 3
    }

    fun write(context: Context) {
        val json = JSONObject()
            .put("prefs", JSONObject().apply {
                prefs.forEach { (file, values) -> put(file, JSONObject().apply { values.forEach { (k, v) -> put(k, typed(v)) } }) }
            })
            .put("files", JSONObject(files))
            .put("saves", JSONArray(saves.map { save ->
                JSONObject().put("id", save.id).put("what", save.what).put("model", save.model).put("rom", save.rom)
                    .put("media", JSONObject().apply { save.media.forEach { (slot, name) -> put(slot.toString(), name) } })
            }))
            .put("profiles", JSONArray(profiles.map { JSONObject().put("family", it.family).put("id", it.id).put("name", it.name) }))
            .put("disks", JSONArray(disks))
            .put("word", word)
            .put("picturedDisk", picturedDisk)
            .put("romMarkTitle", romMarkTitle)
            .put("romMark", romMark)
        recordFile(context).writeText(json.toString(2))
    }

    companion object {
        /** Kept outside the app's own data (shared storage), so the upgrade and restore leave it be. */
        fun dir(context: Context): File = File(context.getExternalFilesDir(null), "upgrade").apply { mkdirs() }
        private fun recordFile(context: Context) = File(dir(context), "seeded.json")
        /** The profile 0.9.0 shared (its share sheet's file). */
        fun exportFile(context: Context) = File(dir(context), "exported.pocket6502profile")

        fun read(context: Context): Seeded {
            val json = JSONObject(recordFile(context).readText())
            val prefs = json.getJSONObject("prefs")
            val files = json.getJSONObject("files")
            return Seeded(
                prefs = prefs.keys().asSequence().associateWith { file ->
                    val values = prefs.getJSONObject(file)
                    values.keys().asSequence().associateWith { untyped(values.getJSONObject(it)) }
                },
                files = files.keys().asSequence().associateWith(files::getString),
                saves = json.getJSONArray("saves").objects().map { save ->
                    val media = save.getJSONObject("media")
                    Save(
                        id = save.getString("id"), what = save.getString("what"), model = save.getInt("model"),
                        media = media.keys().asSequence().associate { it.toInt() to media.getString(it) },
                        rom = save.optString("rom").ifEmpty { null }
                    )
                },
                profiles = json.getJSONArray("profiles").objects().map {
                    Profile(it.getString("family"), it.getString("id"), it.getString("name"))
                },
                disks = json.getJSONArray("disks").let { a -> (0 until a.length()).map(a::getString) },
                word = json.getString("word"),
                picturedDisk = json.getString("picturedDisk"),
                romMarkTitle = json.getString("romMarkTitle"),
                romMark = json.getString("romMark")
            )
        }

        /** Every settings file's values, as [prefs] holds them. */
        fun prefsOf(context: Context): Map<String, Map<String, Any>> =
            File(context.applicationInfo.dataDir, "shared_prefs").listFiles { f -> f.name.endsWith(".xml") }.orEmpty()
                .map { it.name.removeSuffix(".xml") }.sorted()
                .associateWith { name ->
                    context.getSharedPreferences(name, Context.MODE_PRIVATE).all
                        .mapNotNull { (key, value) -> value?.let { key to it } }.toMap()
                }

        /** Every file under filesDir, as [files] holds them. */
        fun filesOf(context: Context): Map<String, String> =
            context.filesDir.walkTopDown().filter { it.isFile }
                .associate { it.relativeTo(context.filesDir).path to sha256(it) }
                .toSortedMap()

        private fun sha256(file: File): String =
            MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }

        // SharedPreferences tells an Int from a Long and a Float, and a set from a string: JSON doesn't.
        private fun typed(value: Any): JSONObject = when (value) {
            is Boolean -> JSONObject().put("t", "boolean").put("v", value)
            is Int -> JSONObject().put("t", "int").put("v", value)
            is Long -> JSONObject().put("t", "long").put("v", value)
            is Float -> JSONObject().put("t", "float").put("v", value.toString())
            is String -> JSONObject().put("t", "string").put("v", value)
            is Set<*> -> JSONObject().put("t", "set").put("v", JSONArray(value.map { it.toString() }.sorted()))
            else -> error("a setting of type ${value::class.java.simpleName}")
        }

        private fun untyped(json: JSONObject): Any = when (val type = json.getString("t")) {
            "boolean" -> json.getBoolean("v")
            "int" -> json.getInt("v")
            "long" -> json.getLong("v")
            "float" -> json.getString("v").toFloat()
            "string" -> json.getString("v")
            "set" -> json.getJSONArray("v").let { a -> (0 until a.length()).mapTo(HashSet()) { a.getString(it) } }
            else -> error("a setting of type $type")
        }

        private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map(::getJSONObject)
    }
}
