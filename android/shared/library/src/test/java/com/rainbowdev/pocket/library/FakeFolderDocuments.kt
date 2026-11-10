package com.rainbowdev.pocket.library

/**
 * A disk folder held in memory, with ids made like phone storage's: the
 * path ("root:Games/Ultima"), so a renamed folder's id changes and so do
 * those of everything inside it. [refused] ids can't be renamed or deleted.
 * Each change to a folder moves its last-changed time on.
 */
class FakeFolderDocuments(vararg paths: String) : FolderDocuments {

    /** Path → true for a folder. The disk folder itself is "". */
    private val entries = sortedMapOf<String, Boolean>("" to true)
    private val modified = HashMap<String, Long>()
    private var clock = 1000L
    val refused = HashSet<String>()

    init {
        for (path in paths) add(path)
    }

    /** Adds [path]; one ending in "/" is a folder. Its folders are added too. */
    fun add(path: String) {
        val clean = path.trimEnd('/')
        val parts = clean.split('/')
        for (i in 1 until parts.size) entries[parts.take(i).joinToString("/")] = true
        entries[clean] = path.endsWith("/")
    }

    fun idOf(path: String) = "root:$path"
    private fun pathOf(id: String) = id.removePrefix("root:")
    private fun parentOf(path: String) = path.substringBeforeLast('/', "")
    private fun nameOf(path: String) = path.substringAfterLast('/')

    fun exists(path: String) = path in entries

    private fun touch(folder: String) {
        modified[folder] = ++clock
    }

    override fun list(folderId: String): List<FolderDocuments.Child>? {
        val folder = pathOf(folderId)
        if (entries[folder] != true) return null
        return entries.filterKeys { it != "" && parentOf(it) == folder }
            .map { (path, dir) -> FolderDocuments.Child(nameOf(path), idOf(path), dir) }
    }

    override fun lastModified(folderId: String): Long = modified[pathOf(folderId)] ?: 1L

    override fun rename(documentId: String, name: String): String? {
        val from = pathOf(documentId)
        if (documentId in refused || from !in entries) return null
        val to = listOf(parentOf(from), name).filter { it.isNotEmpty() }.joinToString("/")
        val moved = entries.filterKeys { it == from || it.startsWith("$from/") }
        moved.keys.forEach(entries::remove)
        for ((path, dir) in moved) entries[to + path.removePrefix(from)] = dir
        touch(parentOf(from))
        return idOf(to)
    }

    override fun delete(documentId: String): Boolean {
        val path = pathOf(documentId)
        if (documentId in refused || path !in entries) return false
        entries.keys.removeAll { it == path || it.startsWith("$path/") }
        touch(parentOf(path))
        return true
    }

    override fun isInside(documentId: String, folderId: String): Boolean {
        val folder = pathOf(folderId)
        return pathOf(documentId).startsWith(if (folder.isEmpty()) "" else "$folder/")
    }
}
