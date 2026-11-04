package com.pocket6502.core

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.GZIPInputStream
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

    val PACKED = setOf("zip", "gz")
    val DISKS = setOf("dsk", "do", "po", "nib", "woz", "2mg", "2img", "hdv")

    fun isPacked(path: String) = File(path).extension.lowercase() in PACKED

    /**
     * Unpacks [packed] next to itself as `<name>.unpacked.<ext>` (ext of the
     * disk inside) and returns that file. Throws [IOException] when there's
     * no disk inside or it's bigger than [MAX_BYTES].
     */
    fun unpack(packed: File): File {
        val (innerName, open) = when (packed.extension.lowercase()) {
            "gz" -> packed.nameWithoutExtension to { GZIPInputStream(packed.inputStream()) as InputStream }
            "zip" -> zipEntry(packed) ?: throw IOException("No disk image inside ${packed.name}")
            else -> throw IOException("${packed.name} isn't a .zip or .gz")
        }
        val ext = innerName.substringAfterLast('.', "").lowercase()
        if (ext !in DISKS) throw IOException("${packed.name} holds $innerName, not a disk image")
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
        DISKS.forEach { unpackedFile(packed, it).delete() }
    }

    private fun unpackedFile(packed: File, ext: String) = File(packed.parentFile, "${packed.name}.unpacked.$ext")

    /** The first disk image in the zip: its name and a way to read it. */
    private fun zipEntry(zip: File): Pair<String, () -> InputStream>? {
        val name = ZipInputStream(zip.inputStream()).use { z ->
            generateSequence { z.nextEntry }
                .firstOrNull { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in DISKS }
                ?.name
        } ?: return null
        return name.substringAfterLast('/') to {
            val z = ZipInputStream(zip.inputStream())
            while (true) {
                val e = z.nextEntry ?: break
                if (e.name == name) return@to z
            }
            z.close()
            throw IOException("$name vanished from ${zip.name}")
        }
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
