package com.rainbowdev.pocket.online

import com.rainbowdev.pocket.media.DiskPlace
import com.rainbowdev.pocket.media.child
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.Charset
import java.util.zip.ZipFile

/**
 * Puts a finished download into the user's folder: saved whole, or a zip's
 * disks ([media]'s) unpacked. A failed save leaves the folder as it was,
 * the user's files untouched. Blocking: call it off the main thread.
 */
class DownloadSaver(private val media: OnlineMedia) {

    /** True if [folder] has a file [name] (REPLACE DISK FILE? asks first). */
    fun isInFolder(folder: DiskPlace, name: String): Boolean =
        folder.disks.child(folder.documentId, name)?.isDirectory == false

    /** The folder's files' document ids by name: one listing instead of a lookup per disk. */
    fun folderFiles(folder: DiskPlace): Map<String, String> =
        folder.disks.list(folder.documentId).orEmpty()
            .filter { !it.isDirectory }
            .associate { it.name to it.documentId }

    /** Which of a zip's [files] are disks to unpack. */
    fun disksIn(files: List<String>): List<String> = ZipUnpack.disks(files, media)

    /** The files in a downloaded zip ([ZipUnpack.fileNames]); null if it can't be read. */
    fun zipFileNames(zip: File): List<String>? = runCatching {
        openZip(zip).use { z -> ZipUnpack.fileNames(z.entries().toList().map { it.name }) }
    }.getOrNull()

    /** Saves [download] as [name] in [folder]; with [replace], over the file of that name already there. */
    fun saveWhole(download: File, name: String, folder: DiskPlace, replace: Boolean) {
        val disks = folder.disks
        var created: String? = null
        try {
            val current = if (replace) {
                disks.child(folder.documentId, name)?.takeIf { !it.isDirectory }?.documentId
            } else null
            val target = current ?: disks.createFile(folder.documentId, name)?.also { created = it }
                ?: throw SaveToFolderException(null)
            download.inputStream().use { input -> disks.openTruncating(target).use { output -> input.copyTo(output) } }
        } catch (e: Exception) {
            created?.let(disks::delete)
            throw if (e is SaveToFolderException) e else SaveToFolderException(e)
        }
    }

    /**
     * Saves [disks] from [zip] into [folder], whose files are [inFolder]. A
     * disk already there is replaced, or kept with [skipClashes]. If one
     * fails, the disks this made are deleted again and none of the user's
     * are touched after it.
     */
    fun unpack(
        zip: File,
        disks: List<String>,
        folder: DiskPlace,
        inFolder: Map<String, String>,
        skipClashes: Boolean
    ): List<UnpackedDisk> {
        val disksHere = folder.disks
        val byName = inFolder.entries.associate { (name, id) -> name.lowercase() to id }
        val created = mutableListOf<String>()
        try {
            openZip(zip).use { z ->
                val entries = z.entries().toList().filterNot { it.isDirectory }
                return disks.map { disk ->
                    val existing = byName[disk.lowercase()]
                    if (existing != null && skipClashes) return@map UnpackedDisk(disk, kept = true)
                    val zipEntry = entries.first { it.name.substringAfterLast('/').substringAfterLast('\\') == disk }
                    if (zipEntry.size > media.largestBytes) throw SaveToFolderException(null)
                    val target = existing ?: disksHere.createFile(folder.documentId, disk)
                        ?.also { created += it } ?: throw SaveToFolderException(null)
                    z.getInputStream(zipEntry).use { input ->
                        disksHere.openTruncating(target).use { output -> copyCapped(input, output) }
                    }
                    UnpackedDisk(disk)
                }
            }
        } catch (e: Exception) {
            created.forEach(disksHere::delete)
            throw if (e is SaveToFolderException) e else SaveToFolderException(e)
        }
    }

    /** Old zips often store names in the DOS code page, which UTF-8 can't read. */
    private fun openZip(file: File): ZipFile =
        runCatching { ZipFile(file).also { z -> z.entries().toList() } }
            .getOrElse { ZipFile(file, Charset.forName("IBM437")) }

    /** Copies at most the family's largest file ([OnlineMedia.largestBytes]): a zip can claim any size. */
    private fun copyCapped(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(32 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > media.largestBytes) throw SaveToFolderException(null)
            output.write(buffer, 0, n)
        }
    }
}
