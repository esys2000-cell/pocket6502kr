package com.pocket6502.disk

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    /**
     * Where each disk sits in the user's disk folder, e.g.
     * "Games/Lode Runner.dsk" ("/"-separated, relative to the folder). Used to
     * export the bookmark's disks back to the same place. Null for bookmarks
     * made before this was recorded, or disks not loaded from the folder.
     */
    val diskPath: String? = null,
    val disk2Path: String? = null,
    val hdPath: String? = null,
    val profileId: String? = null,
    val inputMode: String? = null,
    val appleModelId: Int? = null,
    val videoModeIndex: Int? = null,
    /** Shader catalogue id. Null for saves made before shaders existed. */
    val videoShaderId: String? = null,
    val speedPercent: Int? = null,
    val speakerVolume: Int? = null,
    val mockingboardVolume: Int? = null,
    val audioMuted: Boolean? = null,
    val viewportScale: Float? = null,
    val saveStatePath: String? = null,
    /** When the save state (and its disk snapshots) was made. Null for older bookmarks. */
    val createdAt: Long? = null,
    val lastPlayed: Long = System.currentTimeMillis(),
    /**
     * The last session, saved by itself when the app left the screen: kept
     * out of the ▶ LOAD list and the save-state limit. At most one exists.
     */
    val hidden: Boolean = false,
    /**
     * The game that was running: the one last started by BOOT, RESET or a
     * load, not the disk that happens to be in D1 (disks can be swapped in
     * mid-game). Null in saves from before this was recorded.
     */
    val gameTitle: String? = null,
    /** File name of the disk that game started from. */
    val bootDisk: String? = null,
    /** Where that disk sits in the disk folder ("Games/x.dsk"), or null. */
    val bootPath: String? = null,
    /** File names of that game's disks, to tell its own disks from others. */
    val gameDisks: List<String>? = null
) {
    val thumbnailPath: String?
        get() = saveStatePath?.replaceAfterLast('.', "jpg")

    /** False for saves of hard-disk-only games, which have nothing in D1. */
    val hasDisk1: Boolean
        get() = diskName.isNotEmpty() || diskUri.isNotEmpty() || diskHash != null

    val diskDisplayName: String
        get() = diskName.substringBeforeLast('.').replace('_', ' ')

    val disk2DisplayName: String?
        get() = disk2Name?.substringBeforeLast('.')?.replace('_', ' ')

    val hdDisplayName: String?
        get() = hdName?.substringBeforeLast('.')?.replace('_', ' ')

    /**
     * The game's name for lists: the game that was running; for older saves,
     * the D1 disk, else D2, else the hard disk.
     */
    val gameDisplayName: String
        get() = gameTitle
            ?: bootDisk?.let(RunningGame::displayName)
            ?: when {
                hasDisk1 -> diskDisplayName
                disk2DisplayName != null -> disk2DisplayName!!
                else -> hdDisplayName ?: "Hard disk"
            }

    /** True when the save was made with no disk in any drive. */
    val noDisksInDrives: Boolean
        get() = !hasDisk1 && disk2Name == null && hdName == null
}

class GameBookmarkManager(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("game_bookmarks", Context.MODE_PRIVATE)

    private val lock = Any()

    private val _saves = MutableStateFlow<List<GameBookmark>?>(null)

    /**
     * The ▶ LOAD list, kept current: every change made here (save, delete,
     * last played) shows at once, so the UI never re-reads it by hand. Null
     * until first read; [refreshSaves] reads it (off the main thread).
     */
    val saves: StateFlow<List<GameBookmark>?> = _saves.asStateFlow()

    private val _session = MutableStateFlow<GameBookmark?>(null)

    /**
     * The last session, shown at the top of ▶ LOAD as LAST SESSION. Kept
     * current like [saves]; [refreshSaves] reads it.
     */
    val session: StateFlow<GameBookmark?> = _session.asStateFlow()

    /** Reads the save list from storage into [saves]. Call off the main thread. */
    fun refreshSaves() {
        _saves.value = getAll()
        _session.value = getSession()
    }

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
        val stored = loadStored() ?: return@synchronized
        val referenced = stored.bookmarks
            .flatMap { listOfNotNull(it.diskHash, it.disk2Hash, it.hdHash) }
            .toMutableSet()
        // Entries we couldn't read, and lists set aside as unreadable, may
        // still be recovered: keep every snapshot they mention.
        stored.unreadable.forEach { referenced += hashesIn(it.toString()) }
        prefs.all.forEach { (key, value) ->
            if (key.startsWith(UNREADABLE_BACKUP_PREFIX) && value is String) {
                referenced += hashesIn(value)
            }
        }
        diskSnapshotsDir.listFiles()?.forEach { file ->
            if (file.name !in referenced) file.delete()
        }
    }

    private fun hashesIn(text: String): Set<String> =
        SHA256_HEX.findAll(text).map { it.value }.toSet()

    /** The save states for the ▶ LOAD list: everything but the last session. */
    fun getAll(): List<GameBookmark> = shownSaves(loadStored()?.bookmarks.orEmpty())

    /**
     * The last session (see [GameBookmark.hidden]), if there is one whose
     * machine state is still on disk. A broken one is deleted.
     */
    fun getSession(): GameBookmark? = synchronized(lock) {
        val session = loadStored()?.bookmarks?.firstOrNull { it.hidden } ?: return@synchronized null
        val stateFile = session.saveStatePath?.let { java.io.File(it) }
        if (stateFile != null && stateFile.isFile) return@synchronized session
        deleteSessionLocked()
        null
    }

    /** A new, unused save-state id for a last session. */
    fun newSessionId(): String = SESSION_ID_PREFIX + java.util.UUID.randomUUID()

    /**
     * Makes [session] the last session, replacing the previous one. Its files
     * must already be written. The list is written before the old session's
     * files are deleted, and synchronously, so if the app is killed at any
     * point the stored session is the old one or the new one, never a mix.
     */
    fun replaceSession(session: GameBookmark) = synchronized(lock) {
        require(session.hidden && session.id.startsWith(SESSION_ID_PREFIX))
        val stored = loadForWrite()
        val (bookmarks, replaced) = withSession(stored.bookmarks, session)
        if (!persistNow(bookmarks, stored.unreadable)) {
            deleteFiles(session)
            return@synchronized
        }
        replaced.forEach(::deleteFiles)
        deleteOrphanSessionFiles(keep = session.id)
        pruneDiskSnapshots()
    }

    /** Deletes the last session, if any (DELETE when saving is turned off, or nothing left to resume). */
    fun deleteSession() = synchronized(lock) { deleteSessionLocked() }

    /**
     * Turns the last session into a normal save state in ▶ LOAD (KEEP AS
     * SAVE, when session saving is turned off). Its files are renamed to a
     * normal save's id first: session files nothing points to are deleted as
     * leftovers. False if there was no session or it couldn't be kept.
     */
    fun keepSessionAsSave(): Boolean = synchronized(lock) {
        val stored = loadForWrite()
        val session = stored.bookmarks.firstOrNull { it.hidden } ?: return@synchronized false
        val oldState = session.saveStatePath?.let { java.io.File(it) }
            ?.takeIf { it.isFile } ?: return@synchronized false
        val id = java.util.UUID.randomUUID().toString()
        val newState = java.io.File(saveStatePathFor(id))
        if (!oldState.renameTo(newState)) return@synchronized false
        val oldThumb = session.thumbnailPath?.let { java.io.File(it) }
        val newThumb = java.io.File(thumbnailPathFor(id))
        oldThumb?.takeIf { it.isFile }?.renameTo(newThumb)
        val kept = keptAsSave(session, id, newState.absolutePath)
        val others = stored.bookmarks.filterNot { it.hidden }
        if (!persistNow(listOf(kept) + others, stored.unreadable)) {
            // Put the files back, so the session is still there to try again.
            newState.renameTo(oldState)
            if (oldThumb != null) newThumb.renameTo(oldThumb)
            return@synchronized false
        }
        // Any stray extra sessions go too: there's no session any more.
        stored.bookmarks.filter { it.hidden && it.id != session.id }.forEach(::deleteFiles)
        deleteOrphanSessionFiles(keep = null)
        true
    }

    private fun deleteSessionLocked() {
        val stored = loadForWrite()
        val sessions = stored.bookmarks.filter { it.hidden }
        if (sessions.isEmpty()) return
        if (!persistNow(stored.bookmarks.filterNot { it.hidden }, stored.unreadable)) return
        sessions.forEach(::deleteFiles)
        deleteOrphanSessionFiles(keep = null)
        pruneDiskSnapshots()
    }

    private fun deleteFiles(bookmark: GameBookmark) {
        bookmark.saveStatePath?.let { java.io.File(it).delete() }
        bookmark.thumbnailPath?.let { java.io.File(it).delete() }
    }

    /**
     * Session files no list entry points to: left by a save that was killed
     * before its list entry was written. Only session files, which nothing
     * else writes, so a normal save in progress is never touched.
     */
    private fun deleteOrphanSessionFiles(keep: String?) {
        saveStatesDir.listFiles()?.forEach { file ->
            if (file.name.startsWith(SESSION_ID_PREFIX) && file.nameWithoutExtension != keep) {
                file.delete()
            }
        }
    }

    /**
     * The stored list: the bookmarks we can read, plus the raw entries we
     * can't (written by a newer version, or damaged). Those are written back
     * untouched, so one bad entry never costs the user the others.
     */
    private class Stored(val bookmarks: List<GameBookmark>, val unreadable: List<Any>)

    /** Null when the stored text isn't a list at all. */
    private fun loadStored(): Stored? {
        val json = prefs.getString(KEY_BOOKMARKS, null) ?: return Stored(emptyList(), emptyList())
        val array = try {
            JSONArray(json)
        } catch (_: Exception) {
            return null
        }
        val bookmarks = mutableListOf<GameBookmark>()
        val unreadable = mutableListOf<Any>()
        for (i in 0 until array.length()) {
            val raw = array.opt(i) ?: continue
            val decoded = (raw as? JSONObject)?.let { runCatching { decode(it) }.getOrNull() }
            if (decoded != null) bookmarks += decoded else unreadable += raw
        }
        return Stored(bookmarks.sortedByDescending { it.lastPlayed }, unreadable)
    }

    /**
     * The stored list, ready to be changed and written back. If the stored
     * text can't be read at all, it is first set aside under its own key, so
     * writing the new list can't destroy it.
     */
    private fun loadForWrite(): Stored {
        loadStored()?.let { return it }
        prefs.getString(KEY_BOOKMARKS, null)?.let { broken ->
            prefs.edit()
                .putString(UNREADABLE_BACKUP_PREFIX + System.currentTimeMillis(), broken)
                .remove(KEY_BOOKMARKS)
                .apply()
        }
        return Stored(emptyList(), emptyList())
    }

    fun save(bookmark: GameBookmark) = synchronized(lock) {
        val stored = loadForWrite()
        val all = stored.bookmarks.toMutableList()
        val index = all.indexOfFirst { it.id == bookmark.id }
        if (index >= 0) {
            all[index] = bookmark
        } else {
            all.add(0, bookmark)
        }
        persist(all, stored.unreadable)
    }

    fun updateLastPlayed(id: String) = synchronized(lock) {
        val stored = loadForWrite()
        val all = stored.bookmarks.toMutableList()
        val index = all.indexOfFirst { it.id == id }
        if (index >= 0) {
            all[index] = all[index].copy(lastPlayed = System.currentTimeMillis())
            persist(all, stored.unreadable)
        }
    }

    fun delete(id: String) = synchronized(lock) {
        val stored = loadForWrite()
        val all = stored.bookmarks
        all.firstOrNull { it.id == id }?.let { bookmark ->
            bookmark.saveStatePath?.let { java.io.File(it).delete() }
            bookmark.thumbnailPath?.let { java.io.File(it).delete() }
        }
        persist(all.filter { it.id != id }, stored.unreadable)
        pruneDiskSnapshots()
    }

    private fun persist(bookmarks: List<GameBookmark>, unreadable: List<Any>) {
        prefs.edit().putString(KEY_BOOKMARKS, encodeList(bookmarks, unreadable)).apply()
        publish(bookmarks)
    }

    /** Like [persist], but on disk before it returns. False if the write failed. */
    private fun persistNow(bookmarks: List<GameBookmark>, unreadable: List<Any>): Boolean =
        prefs.edit().putString(KEY_BOOKMARKS, encodeList(bookmarks, unreadable)).commit()
            .also { if (it) publish(bookmarks) }

    private fun publish(bookmarks: List<GameBookmark>) {
        _saves.value = shownSaves(bookmarks)
        _session.value = bookmarks.firstOrNull { it.hidden }
    }

    private fun encodeList(bookmarks: List<GameBookmark>, unreadable: List<Any>): String {
        val array = JSONArray()
        bookmarks.forEach { array.put(encode(it)) }
        unreadable.forEach { array.put(it) }
        return array.toString()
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
        put("diskPath", b.diskPath ?: JSONObject.NULL)
        put("disk2Path", b.disk2Path ?: JSONObject.NULL)
        put("hdPath", b.hdPath ?: JSONObject.NULL)
        put("profileId", b.profileId ?: JSONObject.NULL)
        put("inputMode", b.inputMode ?: JSONObject.NULL)
        put("appleModelId", b.appleModelId ?: JSONObject.NULL)
        put("videoModeIndex", b.videoModeIndex ?: JSONObject.NULL)
        put("videoShaderId", b.videoShaderId ?: JSONObject.NULL)
        put("speedPercent", b.speedPercent ?: JSONObject.NULL)
        put("speakerVolume", b.speakerVolume ?: JSONObject.NULL)
        put("mockingboardVolume", b.mockingboardVolume ?: JSONObject.NULL)
        put("audioMuted", b.audioMuted ?: JSONObject.NULL)
        put("viewportScale", b.viewportScale?.toDouble() ?: JSONObject.NULL)
        put("saveStatePath", b.saveStatePath ?: JSONObject.NULL)
        put("createdAt", b.createdAt ?: JSONObject.NULL)
        put("lastPlayed", b.lastPlayed)
        if (b.hidden) put("hidden", true)
        b.gameTitle?.let { put("gameTitle", it) }
        b.bootDisk?.let { put("bootDisk", it) }
        b.bootPath?.let { put("bootPath", it) }
        b.gameDisks?.let { put("gameDisks", org.json.JSONArray(it)) }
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
        diskPath = json.optStringOrNull("diskPath"),
        disk2Path = json.optStringOrNull("disk2Path"),
        hdPath = json.optStringOrNull("hdPath"),
        profileId = if (json.has("profileId") && !json.isNull("profileId")) json.getString("profileId") else null,
        inputMode = if (json.has("inputMode") && !json.isNull("inputMode")) json.getString("inputMode") else null,
        appleModelId = if (json.has("appleModelId") && !json.isNull("appleModelId")) json.getInt("appleModelId") else null,
        videoModeIndex = if (json.has("videoModeIndex") && !json.isNull("videoModeIndex")) json.getInt("videoModeIndex") else null,
        videoShaderId = json.optStringOrNull("videoShaderId"),
        speedPercent = if (json.has("speedPercent") && !json.isNull("speedPercent")) json.getInt("speedPercent") else null,
        speakerVolume = if (json.has("speakerVolume") && !json.isNull("speakerVolume")) json.getInt("speakerVolume") else null,
        mockingboardVolume = if (json.has("mockingboardVolume") && !json.isNull("mockingboardVolume")) json.getInt("mockingboardVolume") else null,
        audioMuted = if (json.has("audioMuted") && !json.isNull("audioMuted")) json.getBoolean("audioMuted") else null,
        viewportScale = if (json.has("viewportScale") && !json.isNull("viewportScale")) json.getDouble("viewportScale").toFloat() else null,
        saveStatePath = if (json.has("saveStatePath") && !json.isNull("saveStatePath")) json.getString("saveStatePath") else null,
        createdAt = if (json.has("createdAt") && !json.isNull("createdAt")) json.getLong("createdAt") else null,
        lastPlayed = json.optLong("lastPlayed", 0L),
        hidden = json.optBoolean("hidden", false),
        gameTitle = json.optStringOrNull("gameTitle"),
        bootDisk = json.optStringOrNull("bootDisk"),
        bootPath = json.optStringOrNull("bootPath"),
        gameDisks = json.optJSONArray("gameDisks")?.let { a -> List(a.length()) { a.getString(it) } }
    )

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) getString(key) else null

    companion object {
        /** The ▶ LOAD list from the stored one: no last session, last played first (as stored lists read back). */
        fun shownSaves(stored: List<GameBookmark>): List<GameBookmark> =
            stored.filterNot { it.hidden }.sortedByDescending { it.lastPlayed }

        /** Ids (and file names) of last sessions start with this. */
        const val SESSION_ID_PREFIX = "session-"

        /** [session] as a normal save state with [id], whose state file is at [statePath]. */
        fun keptAsSave(session: GameBookmark, id: String, statePath: String): GameBookmark =
            session.copy(id = id, hidden = false, saveStatePath = statePath)

        /**
         * [bookmarks] with [session] as the only hidden one, first in the
         * list; returns the new list and the sessions it replaced.
         */
        fun withSession(
            bookmarks: List<GameBookmark>,
            session: GameBookmark
        ): Pair<List<GameBookmark>, List<GameBookmark>> {
            val (old, kept) = bookmarks.partition { it.hidden || it.id == session.id }
            return (listOf(session) + kept) to old.filter { it.id != session.id }
        }

        private const val KEY_BOOKMARKS = "bookmarks"
        /** Lists that couldn't be read are kept under this prefix + a timestamp. */
        private const val UNREADABLE_BACKUP_PREFIX = "bookmarks_unreadable_"
        private val SHA256_HEX = Regex("[0-9a-f]{64}")
    }
}
