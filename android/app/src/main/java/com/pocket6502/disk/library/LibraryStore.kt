package com.pocket6502.disk.library

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import com.pocket6502.core.AutoStart

/**
 * What the app keeps per disk folder, in app storage (never in the folder):
 * the file list the cards were built from, when the folder last changed, and
 * the user's RENAME / MOVE TO TITLE… edits. Cards are rebuilt from the file
 * list in memory, which is quick; reading the folder is the slow part.
 */
class LibraryStore(context: Context) {

    private val dir = File(context.filesDir, "disk_library").apply { mkdirs() }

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
        val path: List<String> = emptyList()
    )

    private fun key(folderKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(folderKey.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun snapshotFile(folderKey: String) = File(dir, key(folderKey) + ".json")
    private fun editsFile(folderKey: String) = File(dir, key(folderKey) + ".edits.json")

    fun snapshot(folderKey: String): Snapshot? = runCatching {
        val f = snapshotFile(folderKey)
        if (!f.exists()) return null
        val json = JSONObject(f.readText())
        fun pairs(name: String): List<Pair<String, String>> {
            val array = json.optJSONArray(name) ?: return emptyList()
            return List(array.length()) { i ->
                val o = array.getJSONObject(i)
                o.getString("n") to o.getString("id")
            }
        }
        val meta = json.optJSONObject("meta")
        Snapshot(
            pairs("files"), pairs("folders"), json.optLong("folderModified"), json.optLong("builtAt"),
            treeUri = meta?.optString("tree").orEmpty(),
            path = meta?.optString("path").orEmpty().split('/').filter { it.isNotEmpty() }
        )
    }.getOrNull()

    fun saveSnapshot(folderKey: String, snapshot: Snapshot) {
        fun array(items: List<Pair<String, String>>) = JSONArray().apply {
            items.forEach { (n, id) -> put(JSONObject().put("n", n).put("id", id)) }
        }
        val json = JSONObject()
            .put("meta", JSONObject()
                .put("key", folderKey)
                .put("tree", snapshot.treeUri)
                .put("path", snapshot.path.joinToString("/")))
            .put("files", array(snapshot.files))
            .put("folders", array(snapshot.folders))
            .put("folderModified", snapshot.folderModified)
            .put("builtAt", snapshot.builtAt)
        writeAtomically(snapshotFile(folderKey), json.toString())
    }

    fun edits(folderKey: String): LibraryEdits = runCatching {
        val f = editsFile(folderKey)
        if (!f.exists()) return LibraryEdits()
        editsFromJson(f.readText())
    }.getOrDefault(LibraryEdits())

    /**
     * Writes [edits], unless the file was written by a newer app (a higher
     * [EDITS_SCHEMA_VERSION]): that one is kept as it is, so going back to an
     * older version doesn't lose what the newer one saved. Returns false then.
     */
    fun saveEdits(folderKey: String, edits: LibraryEdits): Boolean {
        val f = editsFile(folderKey)
        val existing = if (f.exists()) runCatching { schemaVersion(f.readText()) }.getOrDefault(0) else 0
        if (existing > EDITS_SCHEMA_VERSION) {
            android.util.Log.w("Pocket6502Library", "edits file is schema $existing, newer than $EDITS_SCHEMA_VERSION: not overwritten")
            return false
        }
        writeAtomically(f, editsToJson(edits))
        return true
    }

    companion object {
        /**
         * The library edits file's format. 0 = no number (0.6.0 and before),
         * the same keys as 1 minus `titles`; 2 adds `starts` (START A PROGRAM). `boots` (the disk
         * BOOT starts, picked by the user) came later without a new number: older apps ignore it. Raise it, and convert in
         * [editsFromJson], whenever a key's meaning changes; a new key that
         * older apps can ignore doesn't need it.
         */
        const val EDITS_SCHEMA_VERSION = 2

        /** Ends every half-written save; never a name the library reads. */
        private const val TMP_SUFFIX = ".tmp"

        fun schemaVersion(text: String): Int = JSONObject(text).optInt("schemaVersion", 0)

        /** Reads an edits file of any version; a newer one is read as far as this app understands it. */
        fun editsFromJson(text: String): LibraryEdits {
            val json = JSONObject(text)
            fun map(name: String): Map<String, String> {
                val o = json.optJSONObject(name) ?: return emptyMap()
                return o.keys().asSequence().associateWith { o.getString(it) }
            }
            fun lists(name: String): Map<String, List<String>> {
                val o = json.optJSONObject(name) ?: return emptyMap()
                return o.keys().asSequence().associateWith { k ->
                    val a = o.optJSONArray(k) ?: JSONArray()
                    LibraryEdits.cleanPrograms(List(a.length()) { a.optString(it) })
                }
            }
            fun starts(): Map<String, Map<String, StartFile>> {
                val o = json.optJSONObject("starts") ?: return emptyMap()
                return o.keys().asSequence().associateWith { id ->
                    val byTitle = o.optJSONObject(id) ?: JSONObject()
                    byTitle.keys().asSequence().mapNotNull { title ->
                        val f = byTitle.optJSONObject(title) ?: return@mapNotNull null
                        val file = f.optString("file").take(AutoStart.MAX_NAME)
                        val type = f.optString("type").firstOrNull()
                        val disk = f.optString("disk").lowercase()
                        if (file.isEmpty() || disk.isEmpty() || !AutoStart.canStart(type)) null
                        else title to StartFile(disk, file, type!!)
                    }.toMap()
                }.filterValues { it.isNotEmpty() }
            }
            return LibraryEdits(moves = map("moves"), asDisk = map("asDisk"), renames = map("renames"),
                cards = map("cards"), programs = lists("titles"), starts = starts(),
                boots = map("boots").mapValues { it.value.lowercase() }.filterValues { it.isNotEmpty() })
        }

        fun editsToJson(edits: LibraryEdits): String {
            fun obj(m: Map<String, String>) = JSONObject().apply { m.forEach { (k, v) -> put(k, v) } }
            return JSONObject()
                .put("schemaVersion", EDITS_SCHEMA_VERSION)
                .put("moves", obj(edits.moves))
                .put("asDisk", obj(edits.asDisk))
                .put("renames", obj(edits.renames))
                .put("cards", obj(edits.cards))
                .put("boots", obj(edits.boots))
                .put("titles", JSONObject().apply { edits.programs.forEach { (k, v) -> put(k, JSONArray(v)) } })
                .put("starts", JSONObject().apply {
                    edits.starts.forEach { (id, byTitle) ->
                        put(id, JSONObject().apply {
                            byTitle.forEach { (title, f) ->
                                put(title, JSONObject().put("disk", f.disk).put("file", f.file).put("type", f.type.toString()))
                            }
                        })
                    }
                })
                .toString()
        }
    }

    /** Every folder's snapshot, for finding a missing disk in another built folder. */
    fun allSnapshotFiles(): List<File> =
        dir.listFiles { f -> f.name.endsWith(".json") && !f.name.endsWith(".edits.json") }?.toList().orEmpty()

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
