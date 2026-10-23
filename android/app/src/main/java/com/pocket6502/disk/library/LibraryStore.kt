package com.pocket6502.disk.library

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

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
        val json = JSONObject(f.readText())
        fun map(name: String): Map<String, String> {
            val o = json.optJSONObject(name) ?: return emptyMap()
            return o.keys().asSequence().associateWith { o.getString(it) }
        }
        LibraryEdits(moves = map("moves"), asDisk = map("asDisk"), renames = map("renames"), cards = map("cards"))
    }.getOrDefault(LibraryEdits())

    fun saveEdits(folderKey: String, edits: LibraryEdits) {
        fun obj(m: Map<String, String>) = JSONObject().apply { m.forEach { (k, v) -> put(k, v) } }
        val json = JSONObject()
            .put("moves", obj(edits.moves))
            .put("asDisk", obj(edits.asDisk))
            .put("renames", obj(edits.renames))
            .put("cards", obj(edits.cards))
        writeAtomically(editsFile(folderKey), json.toString())
    }

    /** Every folder's snapshot, for finding a missing disk in another built folder. */
    fun allSnapshotFiles(): List<File> =
        dir.listFiles { f -> f.name.endsWith(".json") && !f.name.endsWith(".edits.json") }?.toList().orEmpty()

    private fun writeAtomically(target: File, text: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(target)) {
            target.delete()
            tmp.renameTo(target)
        }
    }
}
