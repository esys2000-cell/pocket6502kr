package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.core.storage.VersionedFormat
import com.rainbowdev.pocket.library.LibraryStore.GroupCheck
import com.rainbowdev.pocket.library.LibraryStore.Snapshot
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A folder's [Snapshot] as its file in app storage keeps it, and back
 * ([VersionedFormat]). [familyUpgrades] are the family's steps, which know
 * its older files (Apple's: 0.9.0's IIgs checks).
 */
class SnapshotCodec(familyUpgrades: List<FormatUpgrade>) {
    private val format = VersionedFormat(
        StoredSnapshot.serializer(), CURRENT_VERSION, familyUpgrades,
        // The file is the folder's last listing: a newer one is listed again and written over.
        newer = VersionedFormat.Newer.Refused("This folder was listed by a newer version"),
        label = "library folder file", unversioned = UNVERSIONED
    )

    /** A snapshot and the folder it's of ([LibraryStore]'s key). */
    data class FolderSnapshot(val folderKey: String, val snapshot: Snapshot)

    fun encode(folderKey: String, snapshot: Snapshot): String = format.encodeToString(StoredSnapshot.of(folderKey, snapshot))

    /** Throws [IllegalArgumentException] for a file it can't read. */
    fun decode(text: String): FolderSnapshot = format.decodeFromString(text).toFolderSnapshot()

    companion object {
        /** 1: the version written (0.9.0's and the builds' after it had none). */
        const val CURRENT_VERSION = 1

        const val UNVERSIONED = 0
    }
}

/** A snapshot file's JSON, key for key. */
@Serializable
private data class StoredSnapshot(
    val meta: Meta = Meta(),
    val files: List<Entry> = emptyList(),
    val folders: List<Entry> = emptyList(),
    val folderModified: Long = 0,
    val builtAt: Long = 0,
    val groupChecks: Map<String, Check> = emptyMap()
) {
    @Serializable
    data class Meta(val key: String = "", val tree: String = "", val path: String = "")

    /** A disk file or subfolder: its name, document id, (a disk's, when listed) size and (a zip's) disk inside. */
    @Serializable
    data class Entry(
        @SerialName("n") val name: String,
        val id: String,
        @SerialName("s") val size: Long? = null,
        @SerialName("d") val disk: String? = null
    )

    @Serializable
    data class Check(@SerialName("s") val size: Long = -1, @SerialName("g") val groupId: String? = null)

    fun toFolderSnapshot() = SnapshotCodec.FolderSnapshot(meta.key, Snapshot(
        files = files.map { it.name to it.id },
        folders = folders.map { it.name to it.id },
        folderModified = folderModified,
        builtAt = builtAt,
        treeUri = meta.tree,
        path = meta.path.split('/').filter { it.isNotEmpty() },
        sizes = files.mapNotNull { file -> file.size?.let { file.name to it } }.toMap(),
        groupChecks = groupChecks.mapValues { (_, c) -> GroupCheck(c.size, c.groupId?.ifEmpty { null }) },
        zipDisks = files.mapNotNull { file -> file.disk?.let { file.name to it } }.toMap()
    ))

    companion object {
        fun of(folderKey: String, s: Snapshot) = StoredSnapshot(
            meta = Meta(folderKey, s.treeUri, s.path.joinToString("/")),
            files = s.files.map { (name, id) -> Entry(name, id, s.sizes[name], s.zipDisks[name]) },
            folders = s.folders.map { (name, id) -> Entry(name, id) },
            folderModified = s.folderModified,
            builtAt = s.builtAt,
            groupChecks = s.groupChecks.mapValues { (_, c) -> Check(c.size, c.groupId) }
        )
    }
}
