package com.pocket6502.core

import com.pocket6502.disk.DiskFormats
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.GZIPInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

/**
 * `.zip` / `.gz` disks for the IIgs. KEGS can't boot a `.zip` without the
 * name of the disk inside, and opens a `.gz` read-only, so the app unpacks
 * them: the disk inside goes next to the working copy, keeping its own
 * format (KEGS reads `.woz`, `.nib`, `.2mg` itself), and [KegsBridge] mounts
 * that write-protected. A game's saves aren't written back into the archive.
 *
 * Unlike [com.pocket6502.disk.library.DiskImageDecoder] (5.25" catalogs:
 * decodes `.nib`/`.woz` to sectors, 1 MB cap) this keeps the image as it is
 * and allows IIgs sizes, up to [MAX_BYTES].
 */
object KegsDiskUnpack {
    /** A 32 MB hard disk plus headers, as [com.pocket6502.disk.DiskSlotManager.MAX_DISK_BYTES]. */
    const val MAX_BYTES = 40L * 1024 * 1024

    fun isPacked(path: String) = File(path).extension.lowercase() in DiskFormats.PACKED

    /**
     * Unpacks [packed] next to itself as `<name>.unpacked.<ext>` (ext of the
     * disk inside) and returns that file. Throws [IOException] when there's
     * no disk inside or it's bigger than [MAX_BYTES].
     */
    fun unpack(packed: File): File {
        val (innerName, open) = opener(packed.name) { packed.inputStream() }
        val ext = innerName.substringAfterLast('.', "").lowercase()
        val out = unpackedFile(packed, ext)
        val tmp = File(out.parentFile, out.name + ".tmp")
        try {
            open().use { input -> tmp.outputStream().use { copyCapped(input, it, packed.name) } }
            if (!tmp.renameTo(out)) throw IOException("Can't write ${out.name}")
        } finally {
            tmp.delete()
        }
        return out
    }

    /** Deletes what [unpack] made for [packed] (any inner format). */
    fun deleteUnpacked(packed: File) {
        DiskFormats.IMAGES.forEach { unpackedFile(packed, it).delete() }
    }

    /**
     * The disk inside the packed file [packedName], in memory: its file name
     * and bytes. [open] reads the packed file from the start (a zip is read
     * twice). Throws [IOException] as [unpack] does.
     */
    fun read(packedName: String, open: () -> InputStream): Pair<String, ByteArray> {
        val (innerName, openInner) = opener(packedName, open)
        val out = java.io.ByteArrayOutputStream()
        openInner().use { input -> copyCapped(input, out, packedName) }
        return innerName to out.toByteArray()
    }

    /**
     * The first [count] bytes (fewer when it's shorter) of the disk named
     * [fileName], with the disk's own name: for a `.zip` / `.gz` the disk
     * inside, read only that far; any other file as it is. [open] reads
     * the file from the start. Throws [IOException] when a packed file
     * holds no disk.
     */
    fun start(fileName: String, count: Int, open: () -> InputStream): Pair<String, ByteArray> {
        val (name, openDisk) = if (isPacked(fileName)) opener(fileName, open) else fileName to open
        return name to openDisk().use { readUpTo(it, count) }
    }

    /** Up to [count] bytes from [input] (InputStream.readNBytes is API 33; minSdk is 26). */
    private fun readUpTo(input: InputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var got = 0
        while (got < count) {
            val n = input.read(buf, got, count - got)
            if (n < 0) break
            got += n
        }
        return buf.copyOf(got)
    }

    /** The disk's name inside the packed file [packedName] and a way to read it. */
    private fun opener(packedName: String, open: () -> InputStream): Pair<String, () -> InputStream> {
        val (innerName, openInner) = when (packedName.substringAfterLast('.', "").lowercase()) {
            // A .gz holds one file, named after it ("game.dsk.gz" holds "game.dsk").
            "gz" -> packedName.substringBeforeLast('.') to { GZIPInputStream(open()) as InputStream }
            "zip" -> zipEntry(packedName, open) ?: throw IOException("No disk image inside $packedName")
            else -> throw IOException("$packedName isn't a .zip or .gz")
        }
        if (!DiskFormats.isImage(innerName)) throw IOException("$packedName holds $innerName, not a disk image")
        return innerName to openInner
    }

    private fun unpackedFile(packed: File, ext: String) = File(packed.parentFile, "${packed.name}.unpacked.$ext")

    /** The first disk image in the zip: its name and a way to read it. */
    private fun zipEntry(zipName: String, open: () -> InputStream): Pair<String, () -> InputStream>? {
        val name = ZipInputStream(open()).use { z ->
            generateSequence { z.nextIn(zipName) }
                .firstOrNull { !it.isDirectory && DiskFormats.isImage(it.name) }
                ?.name
        } ?: return null
        return name.substringAfterLast('/') to {
            val z = ZipInputStream(open())
            try {
                generateSequence { z.nextIn(zipName) }.firstOrNull { it.name == name }
                    ?: throw IOException("$name vanished from $zipName")
                z
            } catch (e: IOException) {
                z.close()
                throw e
            }
        }
    }

    /** The next entry; a name that isn't UTF-8 (an old zip tool's) is an unreadable file, not a crash. */
    private fun ZipInputStream.nextIn(zipName: String): ZipEntry? =
        try {
            nextEntry
        } catch (e: IllegalArgumentException) {
            throw ZipException("$zipName has a file name that isn't UTF-8").apply { initCause(e) }
        }

    private fun copyCapped(input: InputStream, output: java.io.OutputStream, what: String) {
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > MAX_BYTES) throw IOException("$what unpacks to more than any IIgs disk")
            output.write(buf, 0, n)
        }
    }
}
