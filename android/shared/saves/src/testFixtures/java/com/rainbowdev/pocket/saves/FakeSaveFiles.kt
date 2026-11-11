package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.ScreenGrab
import java.io.File

/**
 * A save list's own files in [dir]: disk copies by hash (each copy's hash is
 * "hash-" + the disk's name, so tests can predict it).
 */
class FakeSaveFiles(private val dir: File) : SaveFiles {
    /** Hashes of the disk copies kept. */
    val copies = mutableSetOf<String>()
    var storeFails = false
    var pruned = false

    override fun saveStatePathFor(id: String) = File(dir, "$id.state").path
    override fun thumbnailPathFor(id: String) = File(dir, "$id.jpg").path
    override fun writeThumbnail(grab: ScreenGrab?, path: String) { File(path).writeText("jpg") }
    override fun diskCopy(hash: String) = if (hash in copies) File(dir, "copy-$hash") else null
    override fun storeDiskCopy(disk: File): String {
        if (storeFails) error("no space")
        return "hash-${disk.name}".also { copies += it }
    }
    override fun pruneDiskCopies() { pruned = true }
}
