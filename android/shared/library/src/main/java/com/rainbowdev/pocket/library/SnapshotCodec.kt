package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.core.storage.VersionedFormat
import com.rainbowdev.pocket.library.LibraryStore.KeptClaim
import com.rainbowdev.pocket.library.LibraryStore.Recognized
import com.rainbowdev.pocket.library.LibraryStore.Snapshot
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * A folder's [Snapshot] as its file in app storage keeps it, and back
 * ([VersionedFormat]). [familyUpgrades] are the family's steps, which know
 * its older files (Apple's: 0.9.0's IIgs checks); the step from 1 is the
 * library's own.
 */
class SnapshotCodec(familyUpgrades: List<FormatUpgrade>) {
    private val format = VersionedFormat(
        StoredSnapshot.serializer(), CURRENT_VERSION, FormatUpgrade.combined(listOf(familyUpgrades, listOf(ChecksAsRecognitions))),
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
        /**
         * 2: files' recognitions (MEDIA_RECOGNITION_DESIGN.md). 1: group
         * checks, from 0.10; 0.9.0's and the builds' before had no version.
         */
        const val CURRENT_VERSION = 2

        const val UNVERSIONED = 0

        /**
         * 1 → 2. A disk check that found the disk's group, `{"s": size, "g":
         * id}`, is that group's claim by signature, as only a check of the
         * disk's own files found one. A check that found none is dropped: the
         * file is looked at again if more than one machine's drives take it.
         */
        private val ChecksAsRecognitions = FormatUpgrade(from = 1) { snapshot ->
            val checks = snapshot["groupChecks"] as? JsonObject ?: return@FormatUpgrade JsonObject(snapshot - "groupChecks")
            val recognitions = checks.mapNotNull { (name, check) ->
                val c = check as? JsonObject ?: return@mapNotNull null
                val group = (c["g"] as? JsonPrimitive)?.content?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                name to buildJsonObject {
                    c["s"]?.let { put("s", it) }
                    put("c", buildJsonArray { add(buildJsonObject { put("g", group); put("c", StoredSnapshot.SIGNATURE) }) })
                }
            }.toMap()
            JsonObject(snapshot - "groupChecks" + ("recognitions" to JsonObject(recognitions)))
        }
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
    val recognitions: Map<String, Recognition> = emptyMap()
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

    /** A file's recognition: its size then, and the claims ([Kept]). */
    @Serializable
    data class Recognition(@SerialName("s") val size: Long = -1, @SerialName("c") val claims: List<Kept> = emptyList())

    /** A claim: the group's id, and its certainty by name ([certaintyName]). */
    @Serializable
    data class Kept(@SerialName("g") val groupId: String, @SerialName("c") val certainty: String)

    fun toFolderSnapshot() = SnapshotCodec.FolderSnapshot(meta.key, Snapshot(
        files = files.map { it.name to it.id },
        folders = folders.map { it.name to it.id },
        folderModified = folderModified,
        builtAt = builtAt,
        treeUri = meta.tree,
        path = meta.path.split('/').filter { it.isNotEmpty() },
        sizes = files.mapNotNull { file -> file.size?.let { file.name to it } }.toMap(),
        recognitions = recognitions.mapValues { (_, r) ->
            // A certainty this version doesn't know (a later one's) is the least sure.
            Recognized(r.size, r.claims.map { KeptClaim(it.groupId, CERTAINTIES[it.certainty] ?: Certainty.BY_EXTENSION) })
        },
        zipDisks = files.mapNotNull { file -> file.disk?.let { file.name to it } }.toMap()
    ))

    companion object {
        fun of(folderKey: String, s: Snapshot) = StoredSnapshot(
            meta = Meta(folderKey, s.treeUri, s.path.joinToString("/")),
            files = s.files.map { (name, id) -> Entry(name, id, s.sizes[name], s.zipDisks[name]) },
            folders = s.folders.map { (name, id) -> Entry(name, id) },
            folderModified = s.folderModified,
            builtAt = s.builtAt,
            recognitions = s.recognitions.mapValues { (_, r) ->
                Recognition(r.size, r.claims.map { Kept(it.groupId, certaintyName(it.certainty)) })
            }
        )

        const val SIGNATURE = "signature"

        /** A certainty as files keep it: a word, not an enum's position, so a later one can be added between. */
        fun certaintyName(certainty: Certainty): String = when (certainty) {
            Certainty.BY_EXTENSION -> "extension"
            Certainty.BY_SHAPE -> "shape"
            Certainty.BY_SIGNATURE -> SIGNATURE
        }

        private val CERTAINTIES = Certainty.entries.associateBy(::certaintyName)
    }
}
