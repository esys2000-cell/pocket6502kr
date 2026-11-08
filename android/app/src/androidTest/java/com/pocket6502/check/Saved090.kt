package com.pocket6502.check

import android.content.Context
import com.pocket6502.core.AppleSlots
import com.pocket6502.screenshots.TourError
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * What 0.9.0 stored, made from what this build stored, where the app keeps
 * it: the app must read both. Call with the app closed, so nothing it has
 * in hand is written over them.
 */
object Saved090 {

    /**
     * Rewrites the saves [ids] (save states or the last session) as 0.9.0
     * kept them (src/test/resources/saves): D1, D2 and the hard disk in
     * fixed fields (`disk*`, `disk2*`, `hd*`), no `media` list.
     */
    fun rewriteSaves(context: Context, ids: Set<String>) {
        val prefs = context.getSharedPreferences(SAVES_PREFS, Context.MODE_PRIVATE)
        val saves = JSONArray(prefs.getString(SAVES_KEY, null) ?: throw TourError("no saves stored"))
        val rewritten = (0 until saves.length()).mapNotNull { saves.optJSONObject(it) }
            .filter { it.optString("id") in ids }
            .onEach(::withDriveFields)
        if (rewritten.size != ids.size) throw TourError("only ${rewritten.size} of the ${ids.size} saves are stored")
        if (!prefs.edit().putString(SAVES_KEY, saves.toString()).commit()) throw TourError("the saves couldn't be written")
    }

    private fun withDriveFields(save: JSONObject) {
        val media = save.optJSONArray("media") ?: throw TourError("save ${save.optString("id")} has no media list")
        save.remove("media")
        for (i in 0 until media.length()) {
            val medium = media.getJSONObject(i)
            val prefix = DRIVE_PREFIXES[medium.getInt("slot")]
                ?: throw TourError("0.9.0 had no drive for slot ${medium.getInt("slot")}")
            for (field in listOf("name", "uri", "hash", "path")) {
                save.put(prefix + field.replaceFirstChar(Char::uppercase), medium.opt(field) ?: JSONObject.NULL)
            }
            save.put("${prefix}WriteProtected", medium.optBoolean("writeProtected", false))
        }
    }

    /**
     * Rewrites the library's check of [fileName] (which machine its contents
     * are for) as 0.9.0 kept it: `"iigsChecks": {name: {"s": size, "iigs": true}}`
     * in place of this build's `groupChecks`, in each folder's file that has it.
     */
    fun rewriteIigsCheck(context: Context, fileName: String) {
        val snapshots = File(context.filesDir, LIBRARY_DIR)
            .listFiles { f -> f.name.endsWith(".json") && !f.name.endsWith(".edits.json") }.orEmpty()
        var found = 0
        for (file in snapshots) {
            val json = JSONObject(file.readText())
            val check = json.optJSONObject("groupChecks")?.optJSONObject(fileName) ?: continue
            json.getJSONObject("groupChecks").remove(fileName)
            val old = json.optJSONObject("iigsChecks") ?: JSONObject().also { json.put("iigsChecks", it) }
            old.put(fileName, JSONObject().put("s", check.getLong("s")).put("iigs", check.has("g")))
            file.writeText(json.toString())
            found++
        }
        if (found == 0) throw TourError("no folder of the library has a check of $fileName")
    }

    /** Where GameBookmarkManager keeps the saves, then as now. */
    private const val SAVES_PREFS = "game_bookmarks"
    private const val SAVES_KEY = "bookmarks"
    /** Where LibraryStore keeps each folder's file list and checks. */
    private const val LIBRARY_DIR = "disk_library"

    private val DRIVE_PREFIXES = mapOf(
        AppleSlots.D1.id.number to "disk",
        AppleSlots.D2.id.number to "disk2",
        AppleSlots.HD.id.number to "hd"
    )
}
