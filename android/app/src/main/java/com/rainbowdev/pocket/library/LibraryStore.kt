package com.rainbowdev.pocket.library

import android.content.Context
import com.rainbowdev.pocket.core.ModelGroup
import java.io.File
import java.security.MessageDigest

/**
 * What the app keeps per disk folder, in app storage (never in the folder):
 * the file list the cards were built from, when the folder last changed, and
 * the user's RENAME / MOVE TO TITLE… edits. Cards are rebuilt from the file
 * list in memory, which is quick; reading the folder is the slow part.
 * [snapshots] reads and writes a folder's file list; [programs] says which
 * saved START A PROGRAM files can still be started.
 */
class LibraryStore(context: Context, private val snapshots: SnapshotCodec, private val programs: ProgramReader) {

    private val dir = File(context.filesDir, "disk_library").apply { mkdirs() }
    private val editsCodec = EditsCodec(programs)

    data class Snapshot(
        /** Disk files (name, document id), as listed at the last BUILD / UPDATE. */
        val files: List<Pair<String, String>>,
        /** Subfolders (name, document id). */
        val folders: List<Pair<String, String>>,
        /** The folder's last-changed time at that listing; 0 if the storage doesn't say. */
        val folderModified: Long,
        val builtAt: Long,
        /** The folder's tree URI and path, so other folders can find its disks. */
        val treeUri: String = "",
        val path: List<String> = emptyList(),
        /** Disk file name → its size in bytes, when the listing gave one. */
        val sizes: Map<String, Long> = emptyMap(),
        /**
         * Disk file name → the model group it's for, found by opening it
         * ([GameLibrary.groupOf]: by its size, else by what's on it) when its
         * card was opened or booted; kept while the file's size stays the same.
         */
        val groupChecks: Map<String, GroupCheck> = emptyMap()
    ) {
        /** -1 when the listing gave no size (a disk added by a download). */
        fun sizeOf(name: String): Long = sizes[name] ?: -1L

        /** File name (lower case) → the group its disk is for: by size, or by the check. */
        fun diskGroups(rules: GameRules): Map<String, ModelGroup> = buildMap {
            for ((name, _) in files) {
                val size = sizeOf(name)
                val byCheck = groupChecks[name]?.takeIf { it.size == size }?.groupId?.let(rules::group)
                (rules.groupBySize(name, size) ?: byCheck)?.let { put(name.lowercase(), it) }
            }
        }

        /** True when [name] needs the check: its size doesn't say, and it isn't checked at this size. */
        fun needsGroupCheck(name: String, rules: GameRules): Boolean {
            val size = sizeOf(name)
            return rules.groupBySize(name, size) == null && groupChecks[name]?.size != size
        }

        /** The checks still true of [newSizes] (an UPDATE): a file's check goes when its size changes. */
        fun checksStillValid(newSizes: Map<String, Long>): Map<String, GroupCheck> =
            groupChecks.filter { (name, c) -> (newSizes[name] ?: -1L) == c.size }

        /** True when a disk has no size: a folder built before sizes were kept, or a download. */
        val missesSizes: Boolean get() = files.any { (name, _) -> name !in sizes }

        /**
         * This with the sizes [listed] (a listing of the folder) gives for its
         * disks that have none; null when it gives none. Files aren't added or
         * dropped: that's UPDATE's.
         */
        fun withListedSizes(listed: Map<String, Long>): Snapshot? {
            val found = files.mapNotNull { (name, _) ->
                if (name in sizes) null else listed[name]?.takeIf { it > 0 }?.let { name to it }
            }
            return if (found.isEmpty()) null else copy(sizes = sizes + found)
        }
    }

    /** One disk's check: its size when checked, and the [ModelGroup.id] it's for (null: none in particular). */
    data class GroupCheck(val size: Long, val groupId: String?)

    private fun key(folderKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(folderKey.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun snapshotFile(folderKey: String) = File(dir, key(folderKey) + ".json")
    private fun editsFile(folderKey: String) = File(dir, key(folderKey) + ".edits.json")

    fun snapshot(folderKey: String): Snapshot? = runCatching {
        val f = snapshotFile(folderKey)
        if (!f.exists()) return null
        snapshots.decode(f.readText()).snapshot
    }.getOrNull()

    fun saveSnapshot(folderKey: String, snapshot: Snapshot) {
        writeAtomically(snapshotFile(folderKey), snapshots.encode(folderKey, snapshot))
    }

    fun edits(folderKey: String): LibraryEdits = runCatching {
        val f = editsFile(folderKey)
        if (!f.exists()) return LibraryEdits()
        editsCodec.decode(f.readText())
    }.getOrDefault(LibraryEdits())

    /**
     * Writes [edits], unless the file was written by a newer app
     * ([EditsCodec.mayWriteOver]): that one is kept as it is, so going back to
     * an older version doesn't lose what the newer one saved. Returns false then.
     */
    fun saveEdits(folderKey: String, edits: LibraryEdits): Boolean {
        val f = editsFile(folderKey)
        if (f.exists() && !runCatching { editsCodec.mayWriteOver(f.readText()) }.getOrDefault(true)) {
            android.util.Log.w("Pocket6502Library", "edits file is newer than ${EditsCodec.CURRENT_VERSION}: not overwritten")
            return false
        }
        writeAtomically(f, editsCodec.encode(edits))
        return true
    }

    companion object {
        /** Ends every half-written save; never a name the library reads. */
        private const val TMP_SUFFIX = ".tmp"
    }

    /** Every other built folder's snapshot (one it can read), for finding a missing disk there. */
    fun otherSnapshots(folderKey: String): List<Snapshot> =
        dir.listFiles { f -> f.name.endsWith(".json") && !f.name.endsWith(".edits.json") }.orEmpty()
            .mapNotNull { f -> runCatching { snapshots.decode(f.readText()) }.getOrNull() }
            .filter { it.folderKey != folderKey }
            .map { it.snapshot }

    private fun writeAtomically(target: File, text: String) {
        // A new, unique temp file each time (createTempFile never hands out a
        // name already there), so two writes can't share one; then a rename,
        // so a reader sees the old file or the new one, never half of one.
        val tmp = File.createTempFile(target.name + ".", TMP_SUFFIX, target.parentFile)
        try {
            tmp.writeText(text)
            if (!tmp.renameTo(target)) {
                target.delete()
                if (!tmp.renameTo(target)) throw java.io.IOException("Couldn't save ${target.name}")
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    /** Deletes temp files left by a write the app didn't finish (it was killed). */
    fun deleteLeftoverTemps() {
        dir.listFiles { f -> f.name.endsWith(TMP_SUFFIX) }?.forEach { it.delete() }
    }
}
