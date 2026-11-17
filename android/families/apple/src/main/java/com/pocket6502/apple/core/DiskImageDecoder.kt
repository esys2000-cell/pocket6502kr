package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.core.fileExtension
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

/**
 * Turns the 5.25" disk formats [DiskDirectory] can't read directly into a
 * plain 140 KB DOS-order image: `.nib` (nibbles), `.woz` (bits), and
 * `.zip` / `.gz` (packed). Separate from the emulator: nothing here touches
 * AppleWin or a running game. The 6-and-2 decoding follows AppleWin's
 * CImageBase::Decode62 / DenibblizeTrack (DiskImageHelper.cpp), and the WOZ
 * layout its CWOZHelper; a sector whose checksum is wrong is left empty.
 * 13-sector (DOS 3.2) disks and copy-protected tracks decode to nothing.
 */
object DiskImageDecoder {

    /** Largest file or unpacked file this reads: a 5.25" .woz is about 234 KB. */
    const val MAX_BYTES = 1024 * 1024

    private const val TRACKS = 35
    private const val SECTORS = 16
    private const val FLOPPY = TRACKS * SECTORS * 256
    private const val NIB1_TRACK = 6656
    private const val NIB2_TRACK = 6384

    /** AppleWin's ms_DiskByte: the 64 disk bytes of 6-and-2 encoding. */
    private val diskBytes = intArrayOf(
        0x96, 0x97, 0x9A, 0x9B, 0x9D, 0x9E, 0x9F, 0xA6, 0xA7, 0xAB, 0xAC, 0xAD, 0xAE, 0xAF, 0xB2, 0xB3,
        0xB4, 0xB5, 0xB6, 0xB7, 0xB9, 0xBA, 0xBB, 0xBC, 0xBD, 0xBE, 0xBF, 0xCB, 0xCD, 0xCE, 0xCF, 0xD3,
        0xD6, 0xD7, 0xD9, 0xDA, 0xDB, 0xDC, 0xDD, 0xDE, 0xDF, 0xE5, 0xE6, 0xE7, 0xE9, 0xEA, 0xEB, 0xEC,
        0xED, 0xEE, 0xEF, 0xF2, 0xF3, 0xF4, 0xF5, 0xF6, 0xF7, 0xF9, 0xFA, 0xFB, 0xFC, 0xFD, 0xFE, 0xFF
    )

    /** Disk byte → its 6-bit value shifted left 2 (AppleWin's sixbitbyte); -1 for a byte that isn't one. */
    private val sixBit = IntArray(256) { -1 }.also { t -> diskBytes.forEachIndexed { i, b -> t[b] = i shl 2 } }

    /** AppleWin's ms_SectorNumber[eDOSOrder]: physical sector → sector in a DOS-order image. */
    private val dosSector = intArrayOf(0x0, 0x7, 0xE, 0x6, 0xD, 0x5, 0xC, 0x4, 0xB, 0x3, 0xA, 0x2, 0x9, 0x1, 0x8, 0xF)

    /** The extensions this turns into sectors (before [DiskDirectory] reads them). */
    val EXTENSIONS = AppleFormats.NIBBLES + Packing.FORMATS

    /** Disks it hands on as they are: their sectors are already there. */
    private val AS_THEY_ARE = AppleFormats.SECTORS + AppleFormats.TWO_IMG

    /**
     * The unpacked or decoded disk: its name (for its format) and bytes.
     * Null when it isn't a 5.25" disk this can decode, or is too big.
     */
    fun unpack(fileName: String, bytes: ByteArray): Pair<String, ByteArray>? {
        if (bytes.size > MAX_BYTES) return null
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "zip" -> fromZip(bytes)
            "gz" -> readCapped(GZIPInputStream(ByteArrayInputStream(bytes)))
                ?.let { inner -> unpackInner(fileName.dropLast(3), inner) }
            "nib" -> nib(bytes)?.let { "$fileName.dsk" to it }
            "woz" -> woz(bytes)?.let { "$fileName.dsk" to it }
            else -> fileName to bytes
        }
    }

    /** A packed file holds a disk; one level only (no zip inside a zip). */
    private fun unpackInner(name: String, bytes: ByteArray): Pair<String, ByteArray>? =
        when (fileExtension(name)) {
            "nib" -> nib(bytes)?.let { "$name.dsk" to it }
            "woz" -> woz(bytes)?.let { "$name.dsk" to it }
            in AS_THEY_ARE -> name to bytes
            else -> null
        }

    private fun fromZip(bytes: ByteArray): Pair<String, ByteArray>? = runCatching {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: return@use null
                val name = e.name.substringAfterLast('/')
                val ext = fileExtension(name)
                if (e.isDirectory || ext !in AS_THEY_ARE + AppleFormats.NIBBLES) continue
                // The size it says may be missing or wrong: the read is capped anyway.
                if (e.size > MAX_BYTES) return@use null
                val inner = readCapped(zip) ?: return@use null
                return@use unpackInner(name, inner)
            }
            @Suppress("UNREACHABLE_CODE") null
        }
    }.getOrNull()

    /** Reads at most [MAX_BYTES]; null if there's more (a zip bomb, or a hard disk). */
    private fun readCapped(input: InputStream): ByteArray? = runCatching {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(32 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > MAX_BYTES) return null
        }
        out.toByteArray()
    }.getOrNull()

    // ---- .nib ----

    private fun nib(bytes: ByteArray): ByteArray? {
        val trackSize = when (bytes.size) {
            TRACKS * NIB1_TRACK -> NIB1_TRACK
            TRACKS * NIB2_TRACK -> NIB2_TRACK
            else -> return null
        }
        val image = ByteArray(FLOPPY)
        var found = 0
        for (t in 0 until TRACKS) {
            val track = IntArray(trackSize) { bytes[t * trackSize + it].toInt() and 0xFF }
            found += decodeTrack(track, t, image)
        }
        return image.takeIf { found > 0 }
    }

    // ---- .woz ----

    private fun woz(b: ByteArray): ByteArray? {
        if (b.size < 12) return null
        val id = String(b, 0, 4, Charsets.US_ASCII)
        if ((id != "WOZ1" && id != "WOZ2") || le32(b, 4) != 0x0A0D0AFF) return null
        var tmap: Int = -1
        var trks: Int = -1
        var diskType = 0
        var o = 12
        while (o + 8 <= b.size) {
            val chunk = String(b, o, 4, Charsets.US_ASCII)
            val size = le32(b, o + 4)
            val data = o + 8
            if (size < 0 || data + size > b.size) break
            when (chunk) {
                "INFO" -> diskType = b[data + 1].toInt() and 0xFF
                "TMAP" -> tmap = data
                "TRKS" -> trks = data
            }
            o = data + size
        }
        if (diskType != 1 || tmap < 0 || trks < 0) return null   // 1 = 5.25"
        val image = ByteArray(FLOPPY)
        var found = 0
        for (t in 0 until TRACKS) {
            val index = b[tmap + t * 4].toInt() and 0xFF
            if (index == 0xFF) continue
            val (start, bitCount) = if (id == "WOZ1") {
                val s = trks + index * NIB1_TRACK
                if (s + NIB1_TRACK > b.size) continue
                s to le16(b, s + 6646 + 2)
            } else {
                val e = trks + index * 8
                if (e + 8 > b.size) continue
                le16(b, e) * 512 to le32(b, e + 4)
            }
            if (bitCount <= 0 || start + (bitCount + 7) / 8 > b.size) continue
            found += decodeTrack(bitsToNibbles(b, start, bitCount), t, image)
        }
        return image.takeIf { found > 0 }
    }

    /** The nibbles a disk controller would read: a byte is done when its top bit is set. */
    private fun bitsToNibbles(b: ByteArray, start: Int, bitCount: Int): IntArray {
        val out = ArrayList<Int>(bitCount / 8 + 16)
        var reg = 0
        // Twice round, so a nibble or sector across the track's end is read whole.
        for (i in 0 until bitCount * 2) {
            val bit = i % bitCount
            val v = (b[start + bit / 8].toInt() shr (7 - bit % 8)) and 1
            reg = (reg shl 1) or v
            if (reg and 0x80 != 0) { out += reg and 0xFF; reg = 0 }
        }
        return out.toIntArray()
    }

    // ---- 6-and-2 sectors ----

    /** Finds each sector on a track (read as a loop) and writes it into [image]. Returns how many. */
    private fun decodeTrack(track: IntArray, t: Int, image: ByteArray): Int {
        val n = track.size
        if (n < 400) return 0
        fun at(i: Int) = track[i % n]
        val done = BooleanArray(SECTORS)
        var i = 0
        // Once round plus a sector's length, so one starting near the end is found.
        while (i < n + 400) {
            if (at(i) == 0xD5 && at(i + 1) == 0xAA && at(i + 2) == 0x96) {
                val sector = ((at(i + 3 + 4) and 0x55) shl 1) or (at(i + 3 + 5) and 0x55)
                // The data field follows within a few dozen nibbles.
                var j = i + 3 + 8
                val limit = j + 64
                while (j < limit && !(at(j) == 0xD5 && at(j + 1) == 0xAA && at(j + 2) == 0xAD)) j++
                if (j < limit && sector in 0 until SECTORS && !done[sector]) {
                    val data = decode62(IntArray(343) { at(j + 3 + it) })
                    if (data != null) {
                        data.copyInto(image, (t * SECTORS + dosSector[sector]) * 256)
                        done[sector] = true
                    }
                }
                i = j
            }
            i++
        }
        return done.count { it }
    }

    /** AppleWin's Decode62: 343 disk bytes → 256 bytes; null if a byte isn't valid or the checksum is wrong. */
    private fun decode62(nibbles: IntArray): ByteArray? {
        val six = IntArray(343)
        for (k in 0 until 343) {
            val v = sixBit[nibbles[k]]
            if (v < 0) return null
            six[k] = v
        }
        // Undo the running exclusive-or; the 343rd value is the checksum.
        val buf = IntArray(342)
        var saved = 0
        for (k in 0 until 342) { buf[k] = saved xor six[k]; saved = buf[k] }
        if (saved != six[342]) return null
        val out = ByteArray(256)
        var low = 0
        var offset = 0xAC
        while (offset != 0x02) {
            if (offset >= 0xAC) {
                out[offset] = ((buf[0x56 + offset] and 0xFC) or ((buf[low] and 0x80) shr 7) or ((buf[low] and 0x40) shr 5)).toByte()
            }
            offset = (offset - 0x56) and 0xFF
            out[offset] = ((buf[0x56 + offset] and 0xFC) or ((buf[low] and 0x20) shr 5) or ((buf[low] and 0x10) shr 3)).toByte()
            offset = (offset - 0x56) and 0xFF
            out[offset] = ((buf[0x56 + offset] and 0xFC) or ((buf[low] and 0x08) shr 3) or ((buf[low] and 0x04) shr 1)).toByte()
            offset = (offset - 0x53) and 0xFF
            low++
        }
        return out
    }

    private fun le16(b: ByteArray, o: Int) = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)
    private fun le32(b: ByteArray, o: Int) = le16(b, o) or (le16(b, o + 2) shl 16)
}
