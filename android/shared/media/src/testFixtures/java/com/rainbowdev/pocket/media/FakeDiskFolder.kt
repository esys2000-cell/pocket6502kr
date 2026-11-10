package com.rainbowdev.pocket.media

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * A [DiskFolder] held in memory, with ids made like phone storage's: the
 * path ("root:Games/Ultima"), so a renamed folder's id changes and so do
 * those of everything inside it. [paths] are added at the start ([add]).
 * [refused] ids can't be renamed or deleted; [writeFailure] is thrown when
 * a file is opened for writing. Each change to a folder moves its
 * last-changed time on.
 */
class FakeDiskFolder(vararg paths: String) : DiskFolder {

    /** Path → its bytes, or null for a folder. The disk folder itself is "". */
    private val entries = sortedMapOf<String, ByteArray?>("" to null)
    private val modified = HashMap<String, Long>()
    private var clock = 1000L
    val refused = HashSet<String>()
    var writeFailure: Exception? = null

    init {
        for (path in paths) add(path)
    }

    /** Adds [path], with its folders; one ending in "/" is a folder, any other an empty file. */
    fun add(path: String) {
        val clean = path.trimEnd('/')
        val parts = clean.split('/')
        for (i in 1 until parts.size) entries[parts.take(i).joinToString("/")] = null
        if (clean !in entries) entries[clean] = if (path.endsWith("/")) null else ByteArray(0)
    }

    fun idOf(path: String) = "root:$path"
    fun exists(path: String) = path in entries
    fun isFolder(path: String) = path in entries && entries[path] == null

    /** What's in the file at [path], or null for a folder or nothing. */
    fun bytes(path: String): ByteArray? = entries[path]

    /** Everything's paths, folders and files, but the disk folder itself. */
    val paths: Set<String> get() = entries.keys - ""

    private fun pathOf(id: String) = id.removePrefix("root:")
    private fun parentOf(path: String) = path.substringBeforeLast('/', "")
    private fun nameOf(path: String) = path.substringAfterLast('/')
    private fun join(parent: String, name: String) = if (parent.isEmpty()) name else "$parent/$name"

    private fun touch(folder: String) {
        modified[folder] = ++clock
    }

    override val treeUri = "content://fake/tree/root"
    override val rootId = idOf("")

    override fun list(folderId: String): List<DiskDocument>? {
        val folder = pathOf(folderId)
        if (!isFolder(folder)) return null
        return entries.filterKeys { it != "" && parentOf(it) == folder }.map { (path, bytes) ->
            DiskDocument(
                name = nameOf(path), documentId = idOf(path), uri = uri(idOf(path)), isDirectory = bytes == null,
                size = bytes?.size?.toLong() ?: 0L, lastModified = modified[path] ?: 1L, canRename = true, canDelete = true
            )
        }
    }

    override fun lastModified(folderId: String): Long = modified[pathOf(folderId)] ?: 1L

    override fun createFolder(parentId: String, name: String): String? = create(parentId, name, null)

    override fun createFile(parentId: String, name: String): String? = create(parentId, name, ByteArray(0))

    private fun create(parentId: String, name: String, bytes: ByteArray?): String? {
        val parent = pathOf(parentId)
        val path = join(parent, name)
        if (!isFolder(parent) || path in entries) return null
        entries[path] = bytes
        touch(parent)
        return idOf(path)
    }

    override fun openTruncating(documentId: String): OutputStream {
        writeFailure?.let { throw it }
        val path = pathOf(documentId)
        if (entries[path] == null) throw java.io.FileNotFoundException(path)
        entries[path] = ByteArray(0)
        return object : ByteArrayOutputStream() {
            override fun close() {
                entries[path] = toByteArray()
            }
        }
    }

    override fun rename(documentId: String, name: String): String? {
        val from = pathOf(documentId)
        if (documentId in refused || from !in entries || from == "") return null
        val to = join(parentOf(from), name)
        val moved = entries.filterKeys { it == from || it.startsWith("$from/") }
        moved.keys.forEach(entries::remove)
        for ((path, bytes) in moved) entries[to + path.removePrefix(from)] = bytes
        touch(parentOf(from))
        return idOf(to)
    }

    override fun delete(documentId: String): Boolean {
        val path = pathOf(documentId)
        if (documentId in refused || path !in entries || path == "") return false
        entries.keys.removeAll { it == path || it.startsWith("$path/") }
        touch(parentOf(path))
        return true
    }

    override fun isInside(documentId: String, folderId: String): Boolean {
        val folder = pathOf(folderId)
        val path = pathOf(documentId)
        return path != folder && (folder.isEmpty() || path.startsWith("$folder/"))
    }

    override fun uri(documentId: String) = "$treeUri/document/$documentId"

    override fun documentIdOf(uri: String): String? = uri.substringAfter("$treeUri/document/", "").ifEmpty { null }
}
