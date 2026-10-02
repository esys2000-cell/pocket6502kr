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
    val hdName: String? = null,
    /**
     * SHA-256 of each disk as it was when the bookmark was made. The bytes are
     * kept in the bookmark manager's snapshot store under this hash. Null for
     * bookmarks made before disk snapshots existed.
     */
    val diskHash: String? = null,
    val disk2Hash: String? = null,
    val hdHash: String? = null,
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
    /** When the save state (and its disk snapshots) was made. Null for older bookmarks. */
    val createdAt: Long? = null,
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

    // --- Disk snapshots (content-addressed: one file per distinct disk content) ---

    private val diskSnapshotsDir: java.io.File
        get() = java.io.File(context.filesDir, "disksnaps").also { it.mkdirs() }

    fun diskSnapshotFile(hash: String): java.io.File = java.io.File(diskSnapshotsDir, hash)

    /** Copies [disk] into the snapshot store and returns its hash. */
    fun storeDiskSnapshot(disk: java.io.File): String {
        val staging = java.io.File(diskSnapshotsDir, "staging-${java.util.UUID.randomUUID()}")
        try {
            val hash = disk.inputStream().use { input ->
                DiskSlotManager.writeFileAtomically(staging) { output ->
                    DiskSlotManager.copyWithSha256(input, output)
                }
            }
            val target = diskSnapshotFile(hash)
            if (target.exists()) {
                staging.delete()
            } else if (!staging.renameTo(target)) {
                staging.delete()
                throw java.io.IOException("could not store disk snapshot")
            }
            return hash
        } catch (e: Exception) {
            staging.delete()
            throw e
        }
    }

    /** Deletes snapshots no bookmark refers to, including leftovers from failed saves. */
    fun pruneDiskSnapshots() = synchronized(lock) {
        // Never prune against an unreadable list: that would delete every snapshot.
        val bookmarks = loadAll() ?: return@synchronized
        val referenced = bookmarks
            .flatMap { listOfNotNull(it.diskHash, it.disk2Hash, it.hdHash) }
            .toSet()
        diskSnapshotsDir.listFiles()?.forEach { file ->
            if (file.name !in referenced) file.delete()
        }
    }

    fun getAll(): List<GameBookmark> = loadAll() ?: emptyList()

    /** Null when the stored list exists but can't be parsed. */
    private fun loadAll(): List<GameBookmark>? {
        val json = prefs.getString("bookmarks", null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { decode(array.getJSONObject(it)) }
                .sortedByDescending { it.lastPlayed }
        } catch (_: Exception) {
            null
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
        pruneDiskSnapshots()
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
        put("hdName", b.hdName ?: JSONObject.NULL)
        put("diskHash", b.diskHash ?: JSONObject.NULL)
        put("disk2Hash", b.disk2Hash ?: JSONObject.NULL)
        put("hdHash", b.hdHash ?: JSONObject.NULL)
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
        put("createdAt", b.createdAt ?: JSONObject.NULL)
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
        hdName = json.optStringOrNull("hdName"),
        diskHash = json.optStringOrNull("diskHash"),
        disk2Hash = json.optStringOrNull("disk2Hash"),
        hdHash = json.optStringOrNull("hdHash"),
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
        createdAt = if (json.has("createdAt") && !json.isNull("createdAt")) json.getLong("createdAt") else null,
        lastPlayed = json.optLong("lastPlayed", 0L)
    )

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) getString(key) else null
}
