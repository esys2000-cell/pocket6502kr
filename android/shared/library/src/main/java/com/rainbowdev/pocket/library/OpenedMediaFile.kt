package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.media.DiskUnpack
import java.io.Closeable
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer

/**
 * A folder's file as [MediaFile]: [open] opens it from the start, and is
 * called only when a family first reads it. A plain file is read where
 * asked; a packed one ([Packing.isPacked]) is unpacked once, in memory, up
 * to [maxBytes] (the largest disk a drive takes). Close it after the
 * families have recognised it.
 */
class OpenedMediaFile(
    override val name: String,
    override val disk: String,
    override val size: Long,
    private val unpack: DiskUnpack,
    private val maxBytes: Long,
    private val open: () -> FileInputStream
) : MediaFile, Closeable {

    private var stream: FileInputStream? = null
    private var unpacked: ByteArray? = null
    private var unreadable = false

    /** True once the file has been opened: a family read it. */
    val opened: Boolean get() = stream != null || unpacked != null || unreadable

    override fun read(offset: Long, length: Int): ByteArray? {
        if (offset < 0 || length < 0 || unreadable) return null
        return try {
            if (Packing.isPacked(name)) slice(unpackedBytes(), offset, length) else readPlain(offset, length)
        } catch (_: IOException) {
            unreadable = true
            null
        }
    }

    private fun unpackedBytes(): ByteArray =
        unpacked ?: unpack.read(name, maxBytes, open).second.also { unpacked = it }

    private fun readPlain(offset: Long, length: Int): ByteArray? {
        val channel = (stream ?: open().also { stream = it }).channel
        val buffer = ByteBuffer.allocate(length)
        while (buffer.hasRemaining()) {
            if (channel.read(buffer, offset + buffer.position()) < 0) return null
        }
        return buffer.array()
    }

    private fun slice(bytes: ByteArray, offset: Long, length: Int): ByteArray? =
        if (offset + length > bytes.size) null else bytes.copyOfRange(offset.toInt(), offset.toInt() + length)

    override fun close() {
        stream?.close()
        stream = null
    }
}
