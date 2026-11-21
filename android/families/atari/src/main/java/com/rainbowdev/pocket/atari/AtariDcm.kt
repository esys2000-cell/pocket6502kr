package com.rainbowdev.pocket.atari

import java.io.ByteArrayOutputStream

/**
 * A DiskComm (`.dcm`) disk unpacked to its sectors, as the core unpacks one
 * to play it (atari800's `CompFile_DCMtoATR`, which this follows step for
 * step, so the disk read here is the disk the Atari sees).
 *
 * A `.dcm` is one or more passes, each a header (the archive's kind, then
 * its flags: last pass, density, pass number) and groups of sectors. A
 * group starts at a sector number; each sector in it is coded against the
 * one before (the same, a changed start or end, runs of one byte, or whole),
 * and a coding with the top bit set is followed by the next sector's.
 * Sectors a pass skips are blank.
 */
internal object AtariDcm {
    /** [bytes]' disk, or null when they aren't a `.dcm` or stop short. */
    fun unpack(bytes: ByteArray): AtariDiskImage? =
        try {
            Unpacker(Input(bytes)).disk()
        } catch (notOne: IllegalStateException) {
            null
        }

    private class Unpacker(private val input: Input) {
        private val out = ByteArrayOutputStream()
        private var sector = 1
        private var sectorSize = 0

        fun disk(): AtariDiskImage {
            val archive = input.byte()
            check(archive == SINGLE_FILE || archive == MULTI_FILE) { "not a DCM" }
            val flags = input.byte()
            check((flags and PASS_NUMBER) == 1) { "pass one first" }
            val (size, count) = when ((flags shr 5) and 3) {
                0 -> AtariDiskImage.SINGLE to STANDARD_SECTORS
                1 -> AtariDiskImage.DOUBLE to STANDARD_SECTORS
                2 -> AtariDiskImage.SINGLE to ENHANCED_SECTORS
                else -> error("unrecognised density")
            }
            sectorSize = size
            var pass = flags
            while (true) {
                pass()
                if ((pass and LAST_PASS) != 0) break
                check(input.byte() == archive) { "a pass of another archive" }
                pass = input.byte()
                check(((pass xor flags) and DENSITY) == 0) { "density changed inside the archive" }
            }
            padTill(count + 1)
            return AtariDiskImage.sectors(out.toByteArray(), sectorSize, sector - 1)
        }

        /** One pass's groups of sectors, up to its end. */
        private fun pass() {
            val buffer = ByteArray(AtariDiskImage.DOUBLE)
            while (true) {
                val first = input.word()
                var coding = input.byte()
                if (coding == END_OF_PASS) return
                check(first >= sector) { "sector $first comes after $sector" }
                padTill(first)
                while (true) {
                    decode(coding and 0x7F, buffer)
                    write(buffer)
                    if ((coding and SEQUENTIAL) == 0) break
                    coding = input.byte()
                    if (coding == END_OF_PASS) return
                }
            }
        }

        /** The next sector into [buffer], coded as [coding] against the sector before it. */
        private fun decode(coding: Int, buffer: ByteArray) {
            when (coding) {
                CHANGED_START -> {
                    var i = input.byte()
                    do buffer[i] = input.byte().toByte() while (i-- != 0)
                }
                DOS_SECTOR -> {
                    input.load(buffer, 123, 5)
                    buffer.fill(buffer[123], 0, 123)
                }
                RUNS -> {
                    var i = 0
                    do {
                        var j = input.byte()
                        if (j < i) {
                            check(j == 0) { "a run going back" }
                            j = AtariDiskImage.DOUBLE
                        }
                        if (i < j) input.load(buffer, i, j - i)
                        if (j >= sectorSize) break
                        i = input.byte()
                        if (i < j) {
                            check(i == 0) { "a run going back" }
                            i = AtariDiskImage.DOUBLE
                        }
                        buffer.fill(input.byte().toByte(), j, i)
                    } while (i < sectorSize)
                }
                CHANGED_END -> {
                    val i = input.byte()
                    check(i < sectorSize) { "a change past the sector" }
                    input.load(buffer, i, sectorSize - i)
                }
                SAME -> Unit
                WHOLE -> input.load(buffer, 0, sectorSize)
                else -> error("unrecognised sector coding $coding")
            }
        }

        /** [buffer] as the next sector: the first three are 128 bytes whatever the density. */
        private fun write(buffer: ByteArray) {
            out.write(buffer, 0, if (sector++ <= BOOT_SECTORS) AtariDiskImage.SINGLE else sectorSize)
        }

        private fun padTill(next: Int) {
            val blank = ByteArray(AtariDiskImage.DOUBLE)
            while (sector < next) write(blank)
        }
    }

    /** The `.dcm`'s bytes, read in order; reading past the end fails. */
    private class Input(private val bytes: ByteArray) {
        private var at = 0

        fun byte(): Int {
            check(at < bytes.size) { "the archive stops short" }
            return bytes[at++].toInt() and 0xFF
        }

        fun word(): Int = byte() or (byte() shl 8)

        fun load(into: ByteArray, offset: Int, length: Int) {
            check(at + length <= bytes.size) { "the archive stops short" }
            bytes.copyInto(into, offset, at, at + length)
            at += length
        }
    }

    private const val SINGLE_FILE = 0xF9
    private const val MULTI_FILE = 0xFA
    private const val LAST_PASS = 0x80
    private const val DENSITY = 0x60
    private const val PASS_NUMBER = 0x1F
    private const val STANDARD_SECTORS = 720
    private const val ENHANCED_SECTORS = 1040
    private const val BOOT_SECTORS = 3

    /** A sector's coding; with this bit set, the next sector's coding follows it. */
    private const val SEQUENTIAL = 0x80
    private const val CHANGED_START = 0x41
    private const val DOS_SECTOR = 0x42
    private const val RUNS = 0x43
    private const val CHANGED_END = 0x44
    private const val END_OF_PASS = 0x45
    private const val SAME = 0x46
    private const val WHOLE = 0x47
}
