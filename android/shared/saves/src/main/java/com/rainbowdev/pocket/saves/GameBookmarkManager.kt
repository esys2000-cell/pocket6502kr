package com.rainbowdev.pocket.saves

import android.content.Context
import android.content.SharedPreferences
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.media.DiskSlotManager
import com.rainbowdev.pocket.media.target
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Required
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/** A save as the save list keeps it ([BookmarkCodec]). */
@Serializable
data class GameBookmark(
    @Required val id: String = java.util.UUID.randomUUID().toString(),
    val name: String = "",
    /** What each slot held, in the machine's slot order; a slot that was empty isn't in it. */
    val media: Map<SlotId, SavedMedium> = emptyMap(),
    val profileId: String? = null,
    val inputMode: String? = null,
    /**
     * Saved with the keyboard pulled down (FULL opened with the keyboard
     * button): the input the button goes back to. Null otherwise, and for
     * saves made before this was recorded.
     */
    val fullReturnMode: String? = null,
    /**
     * WORDS's word lists on when the state was saved, as WORDS writes
     * them. Null for saves
     * made before this was recorded.
     */
    val wordLists: String? = null,
    /** The model it ran on ([com.rainbowdev.pocket.core.MachineModel.storedId]). */
    val modelId: Int? = null,
    val videoModeIndex: Int? = null,
    /** Shader catalogue id. Null for saves made before shaders existed. */
    val videoShaderId: String? = null,
    val speedPercent: Int? = null,
    val speakerVolume: Int? = null,
    /** The sound card's volume, on a model with one. */
    val soundCardVolume: Int? = null,
    val audioMuted: Boolean? = null,
    /**
     * The port the stick drove (0 is PORT 1), on a model with a choice
     * ([com.rainbowdev.pocket.core.MachineModel.joystickPorts]). Null
     * otherwise, and for saves made before this was recorded.
     */
    val joystickPort: Int? = null,
    /**
     * The port device in ([com.rainbowdev.pocket.core.PortDeviceChoice.index]),
     * on a model that takes them ([com.rainbowdev.pocket.core.MouseHardware.InPort]).
     * Null for none, on any model, and for saves made before there were
     * devices, which had none in.
     */
    val portDevice: Int? = null,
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
    val gameDisks: List<String>? = null,
    /**
     * The ROM the save was made on, of the model's alternatives
     * ([RomChoice.label]: the IIgs's "03", "01"), so it
     * loads on that ROM. Null for a model with none, and for saves from
     * before this was recorded (they start on AUTO).
     */
    val romChoice: String? = null
) {
    val thumbnailPath: String?
        get() = saveStatePath?.replaceAfterLast('.', "jpg")

    /**
     * The game's name for lists: the game that was running; for older saves,
     * the first slot's disk.
     */
    val gameDisplayName: String
        get() = gameTitle
            ?: bootDisk?.let(RunningGame::displayName)
            ?: media.values.firstNotNullOfOrNull { it.displayName }
            ?: "Untitled"

    /** True when the save was made with no disk in any drive. */
    val noDisksInDrives: Boolean
        get() = media.isEmpty()
}

class GameBookmarkManager(private val context: Context, private val codec: BookmarkCodec) {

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
     * The last session, shown at the top of ▶ LOAD as AUTOSAVE SESSION. Kept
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
            .flatMap { bookmark -> bookmark.media.values.mapNotNull { it.hash } }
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

    /** Deletes the last session, if any (nothing left to resume). */
    fun deleteSession() = synchronized(lock) { deleteSessionLocked() }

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
    private class Stored(val bookmarks: List<GameBookmark>, val unreadable: List<JsonElement>)

    /** Null when the stored text isn't a list at all. */
    private fun loadStored(): Stored? {
        val json = prefs.getString(KEY_BOOKMARKS, null) ?: return Stored(emptyList(), emptyList())
        val array = runCatching { Json.parseToJsonElement(json) }.getOrNull() as? JsonArray ?: return null
        val bookmarks = mutableListOf<GameBookmark>()
        val unreadable = mutableListOf<JsonElement>()
        for (raw in array) {
            if (raw is JsonNull) continue
            val decoded = (raw as? JsonObject)?.let(codec::decode)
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

    fun delete(id: String) = deleteMany(setOf(id))

    /**
     * Deletes the save states [ids] (and the last session, if it's one of
     * them): the list is written once, then their files go, then disk copies
     * no save uses any more.
     */
    fun deleteMany(ids: Set<String>) = synchronized(lock) {
        if (ids.isEmpty()) return@synchronized
        val stored = loadForWrite()
        val (gone, kept) = stored.bookmarks.partition { it.id in ids }
        if (gone.isEmpty()) return@synchronized
        if (!persistNow(kept, stored.unreadable)) return@synchronized
        gone.forEach(::deleteFiles)
        pruneDiskSnapshots()
    }

    private fun persist(bookmarks: List<GameBookmark>, unreadable: List<JsonElement>) {
        prefs.edit().putString(KEY_BOOKMARKS, encodeList(bookmarks, unreadable)).apply()
        publish(bookmarks)
    }

    /** Like [persist], but on disk before it returns. False if the write failed. */
    private fun persistNow(bookmarks: List<GameBookmark>, unreadable: List<JsonElement>): Boolean =
        prefs.edit().putString(KEY_BOOKMARKS, encodeList(bookmarks, unreadable)).commit()
            .also { if (it) publish(bookmarks) }

    private fun publish(bookmarks: List<GameBookmark>) {
        _saves.value = shownSaves(bookmarks)
        _session.value = bookmarks.firstOrNull { it.hidden }
    }

    private fun encodeList(bookmarks: List<GameBookmark>, unreadable: List<JsonElement>): String =
        JsonArray(bookmarks.map(codec::encode) + unreadable).toString()

    companion object {
        /** The ▶ LOAD list from the stored one: no last session, last played first (as stored lists read back). */
        fun shownSaves(stored: List<GameBookmark>): List<GameBookmark> =
            stored.filterNot { it.hidden }.sortedByDescending { it.lastPlayed }

        /** Ids (and file names) of last sessions start with this. */
        const val SESSION_ID_PREFIX = "session-"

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
