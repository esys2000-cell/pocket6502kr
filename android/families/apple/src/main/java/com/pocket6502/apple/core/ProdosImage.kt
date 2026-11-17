package com.pocket6502.apple.core

import com.pocket6502.apple.disk.ProdosVolume
import com.pocket6502.apple.disk.TwoImgHeader
import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.core.fileExtension
import java.io.FilterInputStream
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.FileChannel

/**
 * The ProDOS volume in a disk image file, read a block at a time, for the
 * IIgs checks ([IigsSystemDisk], [IigsDisk]). Only the blocks asked for are
 * read; a `.zip` / `.gz` is unpacked in memory first.
 */
internal object ProdosImage {

    /**
     * The volume of the disk named [fileName], read through [channel] (opened
     * and closed by the caller), handed to [use]; null when there's none.
     */
    fun <T> read(fileName: String, channel: FileChannel, use: (ProdosVolume?) -> T): T =
        if (Packing.isPacked(fileName)) {
            // From the start each time (a zip is read twice); the caller closes the channel.
            val (inner, bytes) = AppleFormats.UNPACK.read(fileName, AppleSlots.LARGEST_DISK_BYTES) {
                object : FilterInputStream(Channels.newInputStream(channel.position(0))) {
                    override fun close() {}
                }
            }
            use(volumeOf(inner, bytesReader(bytes)))
        } else {
            use(volumeOf(fileName, channelReader(channel)))
        }

    /**
     * The ProDOS volume in the image, or null. A `.2mg` says where its
     * blocks are; `.po` / `.hdv` are blocks; so is a `.dsk` / `.do` bigger
     * than a 5.25" disk (a 5.25" one is never moved, so its sector order
     * doesn't matter to the IIgs checks).
     */
    fun volumeOf(fileName: String, read: (offset: Long, length: Int) -> ByteArray?): ProdosVolume? {
        val (start, length) = when (fileExtension(fileName)) {
            in AppleFormats.TWO_IMG -> {
                val header = read(0, TwoImgHeader.SIZE)?.let(TwoImgHeader::parse) ?: return null
                if (!header.prodosOrder) return null
                header.offset.toLong() to header.length.toLong()
            }
            in AppleFormats.SECTORS + AppleFormats.HARD_DISKS -> 0L to Long.MAX_VALUE     // to the end of the file
            else -> return null
        }
        return ProdosVolume.open { n ->
            val o = n.toLong() * ProdosVolume.BLOCK
            if (n < 0 || o + ProdosVolume.BLOCK > length) null else read(start + o, ProdosVolume.BLOCK)
        }
    }

    fun bytesReader(data: ByteArray): (Long, Int) -> ByteArray? = { offset, length ->
        if (offset < 0 || offset + length > data.size) null
        else data.copyOfRange(offset.toInt(), offset.toInt() + length)
    }

    private fun channelReader(channel: FileChannel): (Long, Int) -> ByteArray? = read@{ offset, length ->
        if (offset < 0 || offset + length > channel.size()) return@read null
        val buffer = ByteBuffer.allocate(length)
        while (buffer.hasRemaining()) {
            if (channel.read(buffer, offset + buffer.position()) < 0) return@read null
        }
        buffer.array()
    }
}
