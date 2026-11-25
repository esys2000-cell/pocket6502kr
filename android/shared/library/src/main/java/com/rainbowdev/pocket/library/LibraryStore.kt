package com.rainbowdev.pocket.library

import android.content.Context
import com.rainbowdev.pocket.core.DiskNames
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.media.DiskDocument
import com.rainbowdev.pocket.media.DiskPlace
import kotlinx.coroutines.sync.Mutex
import java.io.File
import java.security.MessageDigest

/**
 * What the app keeps per disk folder, in app storage (never in the folder):
 * the file list the cards were built from, when the folder last changed, and
 * the user's RENAME / MOVE TO TITLE… edits. Cards are rebuilt from the file
 * list in memory, which is quick; reading the folder is the slow part.
 * [snapshots] reads and writes a folder's file list; [programs] says which
 * saved START A PROGRAM files can still be started. A folder's pictures
 * ([GamePictures]) are kept here too, in [dir]'s pictures folder.
 */
class LibraryStore(private val dir: File, private val snapshots: SnapshotCodec, private val programs: MachineReaders) {

    constructor(context: Context, snapshots: SnapshotCodec, programs: MachineReaders) :
        this(directory(context), snapshots, programs)

    init {
        dir.mkdirs()
    }

    private val editsCodec = EditsCodec(programs)

    /**
     * Every read-change-save of the files here waits its turn, so two at
     * once (several downloads ending together, a zip's disks, a folder
     * renamed during a BUILD) can't read the same old file and save over
     * each other.
     */
    val writes = Mutex()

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
         * Disk file name → what the families it could be for said of it
         * ([FileMachines.recognize]), for a file more than one machine's
         * drives take whose name and size didn't settle it, so it was opened
         * ([FileMachines.recognizeUnread] works the others out each time);
         * kept while the file's size stays the same.
         */
        val recognitions: Map<String, Recognized> = emptyMap(),
        /**
         * Zip file name → the disk inside it, read by the listing that found
         * the zip; kept while the zip's size stays the same. A zip holding no
         * disk an app's drive takes isn't one of [files].
         */
        val zipDisks: Map<String, String> = emptyMap()
    ) {
        /** -1 when the listing gave no size (a disk added by a download). */
        fun sizeOf(name: String): Long = sizes[name] ?: -1L

        /** The size of the disk [name] holds: its own, or -1 for a packed file's, which isn't known without unpacking it. */
        fun diskSizeOf(name: String): Long = if (Packing.isPacked(name)) -1L else sizeOf(name)

        /** The disk each of [files] holds. */
        val diskNames: DiskNames get() = DiskNames(zipDisks)

        /** The disk read in the zip [name] by this listing, if the zip is still [size] bytes. */
        fun zipDiskAt(name: String, size: Long): String? = zipDisks[name]?.takeIf { size > 0 && sizes[name] == size }

        /**
         * What this folder's files are, for [machines]' families: the disk
         * each holds, and the machine each is for, from its recognition
         * ([claimsOf]). [library] names the groups kept by id.
         */
        fun folderFiles(machines: FileMachines, library: GameRules): FolderFiles {
            val looked = files.map { (name, _) -> FileMachines.Looked(name, diskNames.of(name), claimsOf(name, machines, library)) }
            return FolderFiles(diskNames, machines.machines(looked))
        }

        /** [base] (the library's rules) for this folder's files: each the family's of its machine. */
        fun rules(base: GameRules, machines: FileMachines): GameRules = base.forFolder(folderFiles(machines, base))

        /**
         * True when [name] is to be recognised: more than one machine's
         * drives take its disk, and it has no recognition that still holds
         * ([claimsOf]).
         */
        fun needsLook(name: String, machines: FileMachines, library: GameRules): Boolean {
            val disk = diskNames.of(name) ?: return false
            return machines.needsLook(disk) && claimsOf(name, machines, library) == null
        }

        /**
         * [name]'s claims: from its name and size when they settle it
         * ([FileMachines.recognizeUnread]); else as it was recognised, while
         * its size is the same and [library] knows every group they name;
         * null otherwise, so it's opened and recognised (again): a newer
         * version's machine isn't this one's to weigh.
         */
        private fun claimsOf(name: String, machines: FileMachines, library: GameRules): List<Claim>? {
            val disk = diskNames.of(name) ?: return null
            machines.recognizeUnread(name, disk, diskSizeOf(name))?.let { return it }
            val recognized = recognitions[name]?.takeIf { it.size == sizeOf(name) } ?: return null
            return recognized.claims.map { kept -> Claim(library.group(kept.groupId) ?: return null, kept.certainty) }
        }

        /** The recognitions still true of [newSizes] (an UPDATE): a file's goes when its size changes. */
        fun recognitionsStillValid(newSizes: Map<String, Long>): Map<String, Recognized> =
            recognitions.filter { (name, r) -> (newSizes[name] ?: -1L) == r.size }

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

        /**
         * This after the folder was renamed or had things deleted, from
         * [listed] (a listing now): its disks take their ids there, those no
         * longer there go, and its subfolders are [listed]'s. No disk is
         * added: that's UPDATE's, which makes their cards.
         */
        fun relisted(listed: List<DiskDocument>): Snapshot {
            val ids = listed.filter { !it.isDirectory }.associate { it.name to it.documentId }
            val kept = files.mapNotNull { (name, _) -> ids[name]?.let { name to it } }
            val names = kept.mapTo(HashSet()) { it.first }
            return copy(
                files = kept,
                folders = listed.filter { it.isDirectory }.map { it.name to it.documentId },
                sizes = sizes.filterKeys { it in names },
                recognitions = recognitions.filterKeys { it in names },
                zipDisks = zipDisks.filterKeys { it in names }
            )
        }
    }

    /** One file's recognition: its size when recognised, and each family's claims, by [ModelGroup.id]. */
    data class Recognized(val size: Long, val claims: List<KeptClaim>)

    /** A [Claim] as it's kept: the group by its id, which a later version may not know. */
    data class KeptClaim(val groupId: String, val certainty: Certainty)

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
            android.util.Log.w("PocketLibrary", "edits file is newer than ${EditsCodec.CURRENT_VERSION}: not overwritten")
            return false
        }
        writeAtomically(f, editsCodec.encode(edits))
        return true
    }

    companion object {
        /** Ends every half-written save; never a name the library reads. */
        private const val TMP_SUFFIX = ".tmp"

        /** Where the app keeps the library, in app storage. */
        fun directory(context: Context) = File(context.filesDir, "disk_library")

        /** The key of the folder [documentId] of the disk folder [treeUri]. */
        fun keyOf(treeUri: String, documentId: String): String = "$treeUri|$documentId"
    }

    /** The picture file of the card [gameId] in the folder [folderKey] (it may not exist). */
    fun pictureFile(folderKey: String, gameId: String): File = GamePictures.file(dir, folderKey, gameId)

    /** Every built folder's snapshot that can be read, with its key. */
    private fun allSnapshots(): List<SnapshotCodec.FolderSnapshot> =
        dir.listFiles { f -> f.name.endsWith(".json") && !f.name.endsWith(".edits.json") }.orEmpty()
            .mapNotNull { f -> runCatching { snapshots.decode(f.readText()) }.getOrNull() }

    /** Every other built folder's snapshot (one it can read), for finding a missing disk there. */
    fun otherSnapshots(folderKey: String): List<Snapshot> =
        allSnapshots().filter { it.folderKey != folderKey }.map { it.snapshot }

    /** The built folders of the disk folder [treeUri] at [path] or inside it. */
    fun snapshotsUnder(treeUri: String, path: List<String>): List<SnapshotCodec.FolderSnapshot> =
        allSnapshots().filter { it.snapshot.treeUri == treeUri && it.snapshot.path.take(path.size) == path }

    /**
     * A folder was renamed, so its key is now [to]: [snapshot] (its listing
     * there) is saved under it, and its edits and the pictures of [cardIds]
     * move over.
     */
    fun moveFolder(from: String, to: String, snapshot: Snapshot, cardIds: Collection<String>) {
        saveSnapshot(to, snapshot)
        if (from == to) return
        moveIfThere(editsFile(from), editsFile(to))
        for (id in cardIds) moveIfThere(pictureFile(from, id), pictureFile(to, id))
        snapshotFile(from).delete()
    }

    /** Cards of the folder [folderKey] that are gone: their pictures go. */
    fun forgetCards(folderKey: String, cardIds: Collection<String>) {
        for (id in cardIds) pictureFile(folderKey, id).delete()
    }

    /** A folder was deleted: its snapshot, edits and the pictures of [cardIds] go. */
    fun forgetFolder(folderKey: String, cardIds: Collection<String>) {
        forgetCards(folderKey, cardIds)
        editsFile(folderKey).delete()
        snapshotFile(folderKey).delete()
    }

    private fun moveIfThere(from: File, to: File) {
        if (!from.exists()) return
        to.parentFile?.mkdirs()
        if (!from.renameTo(to)) throw java.io.IOException("Couldn't move ${from.name}")
    }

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

/** What the library keeps [this] folder's files under ([LibraryStore]). */
val DiskPlace.libraryKey: String get() = LibraryStore.keyOf(disks.treeUri, documentId)
