package com.pocket6502.disk

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class GameBookmark(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String = "",
    val diskUri: String,
    val diskName: String,
    val disk2Uri: String? = null,
    val disk2Name: String? = null,
    val hdUri: String? = null,
    val profileId: String? = null,
    val inputMode: String? = null,
    val appleModelId: Int? = null,
    val videoModeIndex: Int? = null,
    val speedPercent: Int? = null,
    val speakerVolume: Int? = null,
    val mockingboardVolume: Int? = null,
    val audioMuted: Boolean? = null,
    val viewportScale: Float? = null,
    val saveStatePath: String? = null,
    val lastPlayed: Long = System.currentTimeMillis()
) {
    val thumbnailPath: String?
        get() = saveStatePath?.replaceAfterLast('.', "jpg")

    val diskDisplayName: String
        get() = diskName.substringBeforeLast('.').replace('_', ' ')

    val disk2DisplayName: String?
        get() = disk2Name?.substringBeforeLast('.')?.replace('_', ' ')
}

class GameBookmarkManager(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("game_bookmarks", Context.MODE_PRIVATE)

    private val lock = Any()

    private val saveStatesDir: java.io.File
        get() = java.io.File(context.filesDir, "savestates").also { it.mkdirs() }

    fun saveStatePathFor(bookmarkId: String): String =
        java.io.File(saveStatesDir, "$bookmarkId.yaml").absolutePath

    fun thumbnailPathFor(bookmarkId: String): String =
        java.io.File(saveStatesDir, "$bookmarkId.jpg").absolutePath

    fun getAll(): List<GameBookmark> {
        val json = prefs.getString("bookmarks", null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { decode(array.getJSONObject(it)) }
                .sortedByDescending { it.lastPlayed }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getLastPlayed(): GameBookmark? = getAll().firstOrNull()

    fun save(bookmark: GameBookmark) = synchronized(lock) {
        val all = getAll().toMutableList()
        val index = all.indexOfFirst { it.id == bookmark.id }
        if (index >= 0) {
            all[index] = bookmark
        } else {
            all.add(0, bookmark)
        }
        persist(all)
    }

    fun updateLastPlayed(id: String) = synchronized(lock) {
        val all = getAll().toMutableList()
        val index = all.indexOfFirst { it.id == id }
        if (index >= 0) {
            all[index] = all[index].copy(lastPlayed = System.currentTimeMillis())
            persist(all)
        }
    }

    fun delete(id: String) = synchronized(lock) {
        val all = getAll()
        all.firstOrNull { it.id == id }?.let { bookmark ->
            bookmark.saveStatePath?.let { java.io.File(it).delete() }
            bookmark.thumbnailPath?.let { java.io.File(it).delete() }
        }
        persist(all.filter { it.id != id })
    }

    fun updateProfile(id: String, profileId: String?) = synchronized(lock) {
        val all = getAll().toMutableList()
        val index = all.indexOfFirst { it.id == id }
        if (index >= 0) {
            all[index] = all[index].copy(profileId = profileId)
            persist(all)
        }
    }

    private fun persist(bookmarks: List<GameBookmark>) {
        val array = JSONArray()
        bookmarks.forEach { array.put(encode(it)) }
        prefs.edit().putString("bookmarks", array.toString()).apply()
    }

    private fun encode(b: GameBookmark) = JSONObject().apply {
        put("id", b.id)
        put("name", b.name)
        put("diskUri", b.diskUri)
        put("diskName", b.diskName)
        put("disk2Uri", b.disk2Uri ?: JSONObject.NULL)
        put("disk2Name", b.disk2Name ?: JSONObject.NULL)
        put("hdUri", b.hdUri ?: JSONObject.NULL)
        put("profileId", b.profileId ?: JSONObject.NULL)
        put("inputMode", b.inputMode ?: JSONObject.NULL)
        put("appleModelId", b.appleModelId ?: JSONObject.NULL)
        put("videoModeIndex", b.videoModeIndex ?: JSONObject.NULL)
        put("speedPercent", b.speedPercent ?: JSONObject.NULL)
        put("speakerVolume", b.speakerVolume ?: JSONObject.NULL)
        put("mockingboardVolume", b.mockingboardVolume ?: JSONObject.NULL)
        put("audioMuted", b.audioMuted ?: JSONObject.NULL)
        put("viewportScale", b.viewportScale?.toDouble() ?: JSONObject.NULL)
        put("saveStatePath", b.saveStatePath ?: JSONObject.NULL)
        put("lastPlayed", b.lastPlayed)
    }

    private fun decode(json: JSONObject) = GameBookmark(
        id = json.getString("id"),
        name = json.optString("name", ""),
        diskUri = json.getString("diskUri"),
        diskName = json.getString("diskName"),
        disk2Uri = if (json.has("disk2Uri") && !json.isNull("disk2Uri")) json.getString("disk2Uri") else null,
        disk2Name = if (json.has("disk2Name") && !json.isNull("disk2Name")) json.getString("disk2Name") else null,
        hdUri = if (json.has("hdUri") && !json.isNull("hdUri")) json.getString("hdUri") else null,
        profileId = if (json.has("profileId") && !json.isNull("profileId")) json.getString("profileId") else null,
        inputMode = if (json.has("inputMode") && !json.isNull("inputMode")) json.getString("inputMode") else null,
        appleModelId = if (json.has("appleModelId") && !json.isNull("appleModelId")) json.getInt("appleModelId") else null,
        videoModeIndex = if (json.has("videoModeIndex") && !json.isNull("videoModeIndex")) json.getInt("videoModeIndex") else null,
        speedPercent = if (json.has("speedPercent") && !json.isNull("speedPercent")) json.getInt("speedPercent") else null,
        speakerVolume = if (json.has("speakerVolume") && !json.isNull("speakerVolume")) json.getInt("speakerVolume") else null,
        mockingboardVolume = if (json.has("mockingboardVolume") && !json.isNull("mockingboardVolume")) json.getInt("mockingboardVolume") else null,
        audioMuted = if (json.has("audioMuted") && !json.isNull("audioMuted")) json.getBoolean("audioMuted") else null,
        viewportScale = if (json.has("viewportScale") && !json.isNull("viewportScale")) json.getDouble("viewportScale").toFloat() else null,
        saveStatePath = if (json.has("saveStatePath") && !json.isNull("saveStatePath")) json.getString("saveStatePath") else null,
        lastPlayed = json.optLong("lastPlayed", 0L)
    )
}
