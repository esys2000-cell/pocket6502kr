package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.fileExtension
import java.io.ByteArrayOutputStream

/**
 * An Atari disk image's sectors, numbered from 1 as the drive numbers them:
 * an `.atr` (a 16-byte header giving the sector size), an `.xfd` (bare
 * 128-byte sectors) or a DiskComm `.dcm`, unpacked ([AtariDcm]). The first three sectors are 128 bytes whatever the
 * density, as the OS boots them; a double-density `.atr` keeps them so, or
 * (some tools) padded to 256.
 */
internal class AtariDiskImage private constructor(
    private val bytes: ByteArray,
    private val first: Int,
    val sectorSize: Int,
    val sectors: Int,
    private val bootPadded: Boolean
) {
    /** Sector [n]'s bytes; null outside the disk. */
    fun sector(n: Int): ByteArray? {
        if (n !in 1..sectors) return null
        val boot = n <= BOOT_SECTORS
        val size = if (boot) SINGLE else sectorSize
        val at = when {
            boot -> first + (n - 1) * (if (bootPadded) sectorSize else SINGLE)
            else -> first + BOOT_SECTORS * (if (bootPadded) sectorSize else SINGLE) + (n - 1 - BOOT_SECTORS) * sectorSize
        }
        return if (at + size <= bytes.size) bytes.copyOfRange(at, at + size) else null
    }

    companion object {
        const val SINGLE = 128
        const val DOUBLE = 256
        private const val BOOT_SECTORS = 3
        private const val ATR_HEADER = 16
        private const val ATR_MAGIC_LOW = 0x96
        private const val ATR_MAGIC_HIGH = 0x02

        /** [bytes] as the image its [fileName]'s extension says; null for another kind, or one that isn't. */
        fun of(fileName: String, bytes: ByteArray): AtariDiskImage? = when (fileExtension(fileName)) {
            "atr" -> atr(bytes)
            "xfd" -> if (bytes.isNotEmpty() && bytes.size % SINGLE == 0) AtariDiskImage(bytes, 0, SINGLE, bytes.size / SINGLE, false) else null
            "dcm" -> AtariDcm.unpack(bytes)
            else -> null
        }

        /** [count] sectors laid end to end, the first three 128 bytes and the rest [sectorSize]: an unpacked disk's. */
        fun sectors(bytes: ByteArray, sectorSize: Int, count: Int): AtariDiskImage = AtariDiskImage(bytes, 0, sectorSize, count, false)

        private fun atr(bytes: ByteArray): AtariDiskImage? {
            if (bytes.size <= ATR_HEADER || byte(bytes, 0) != ATR_MAGIC_LOW || byte(bytes, 1) != ATR_MAGIC_HIGH) return null
            val size = byte(bytes, 4) or (byte(bytes, 5) shl 8)
            val data = bytes.size - ATR_HEADER
            return when (size) {
                SINGLE -> AtariDiskImage(bytes, ATR_HEADER, SINGLE, data / SINGLE, false)
                DOUBLE -> {
                    val packed = data >= BOOT_SECTORS * SINGLE && (data - BOOT_SECTORS * SINGLE) % DOUBLE == 0
                    if (packed) AtariDiskImage(bytes, ATR_HEADER, DOUBLE, BOOT_SECTORS + (data - BOOT_SECTORS * SINGLE) / DOUBLE, false)
                    else AtariDiskImage(bytes, ATR_HEADER, DOUBLE, data / DOUBLE, true)
                }
                else -> null
            }
        }

        private fun byte(bytes: ByteArray, at: Int) = bytes[at].toInt() and 0xFF
    }
}

/**
 * Atari DOS 2's files: DOS 2.0 and 2.5, and MyDOS's disks laid out the same.
 * The directory is sectors 361 to 368, eight 16-byte entries each; a file is
 * a chain of sectors from its first, each ending in three bytes: the file's
 * number (its place in the directory) with the next sector's high bits, the
 * next sector's low byte, and how many of the sector's bytes are the file's.
 * A file flagged for 16-bit links (MyDOS, past sector 1023) has no number:
 * both bytes are the next sector.
 */
internal object AtariDos {
    /** A file: [name] as DOS shows it ("AUTORUN.SYS"), its directory [number], its [first] sector and length in [sectors]. */
    data class Entry(val name: String, val number: Int, val first: Int, val sectors: Int, val wideLinks: Boolean)

    /**
     * The files of [disk], in directory order; null when it isn't a DOS 2
     * disk (a boot disk has no directory: its entries there aren't names).
     */
    fun entries(disk: AtariDiskImage): List<Entry>? {
        val entries = mutableListOf<Entry>()
        for (s in 0 until DIRECTORY_SECTORS) {
            val sector = disk.sector(DIRECTORY + s) ?: return null
            for (slot in 0 until ENTRIES_PER_SECTOR) {
                val at = slot * ENTRY_BYTES
                val flags = sector[at].toInt() and 0xFF
                if (flags == NEVER_USED) return entries.takeIf { it.isNotEmpty() || isDos2(disk) }
                if (flags and DELETED != 0 || flags and IN_USE == 0) continue
                entries += entry(sector, at, flags, s * ENTRIES_PER_SECTOR + slot, disk) ?: return null
            }
        }
        return entries.takeIf { it.isNotEmpty() || isDos2(disk) }
    }

    /** A sector of a file: its [number] on the disk, and how many of its first bytes are the file's. */
    data class FileSector(val number: Int, val used: Int)

    /** [entry]'s sectors, in order; null when its chain leaves the disk, loops or isn't its own. */
    fun sectors(disk: AtariDiskImage, entry: Entry): List<FileSector>? {
        val chain = mutableListOf<FileSector>()
        val seen = HashSet<Int>()
        var next = entry.first
        while (next != 0) {
            if (!seen.add(next)) return null
            val sector = disk.sector(next) ?: return null
            val link = sector.size - LINK_BYTES
            val high = sector[link].toInt() and 0xFF
            val low = sector[link + 1].toInt() and 0xFF
            val used = (sector[link + 2].toInt() and 0xFF).let { if (sector.size == AtariDiskImage.SINGLE) it and 0x7F else it }
            if (used > link) return null
            chain += FileSector(next, used)
            if (entry.wideLinks) {
                next = (high shl 8) or low
            } else {
                if (high shr 2 != entry.number) return null
                next = ((high and 0x03) shl 8) or low
            }
        }
        return chain
    }

    /** [entry]'s bytes, its sectors' data in order; null as [sectors]. */
    fun read(disk: AtariDiskImage, entry: Entry): ByteArray? {
        val out = ByteArrayOutputStream()
        for (sector in sectors(disk, entry) ?: return null) out.write(disk.sector(sector.number) ?: return null, 0, sector.used)
        return out.toByteArray()
    }

    /** A DOS binary's first two bytes ($FFFF): a program DOS's L (BINARY LOAD) runs, as the core's own loader does. */
    fun isProgram(bytes: ByteArray): Boolean =
        bytes.size > 2 && bytes[0] == BINARY_HEADER && bytes[1] == BINARY_HEADER

    /**
     * A program as Atari BASIC's SAVE writes it: seven words, BASIC's
     * pointers less LOMEM (so the first is 0, the variable name table at
     * $100), in order, the file's tables running to the last. Turbo-BASIC
     * writes the same header for programs Atari BASIC can't run: the
     * reader tells them apart by name.
     */
    fun isBasic(bytes: ByteArray): Boolean {
        if (bytes.size < BASIC_HEADER) return false
        val pointers = (0 until BASIC_HEADER / 2).map { (bytes[2 * it].toInt() and 0xFF) or ((bytes[2 * it + 1].toInt() and 0xFF) shl 8) }
        return pointers[0] == 0 && pointers[1] == BASIC_TABLES && pointers.drop(1).zipWithNext().all { (a, b) -> a <= b } &&
            bytes.size == BASIC_HEADER + pointers.last() - BASIC_TABLES
    }

    private fun entry(sector: ByteArray, at: Int, flags: Int, number: Int, disk: AtariDiskImage): Entry? {
        fun byte(i: Int) = sector[at + i].toInt() and 0xFF
        val name = text(sector, at + NAME, NAME_LENGTH)
        val extension = text(sector, at + EXTENSION, EXTENSION_LENGTH)
        if (name == null || extension == null || name.isEmpty() || !name.first().isLetter()) return null
        val first = byte(3) or (byte(4) shl 8)
        if (first !in 1..disk.sectors) return null
        return Entry(if (extension.isEmpty()) name else "$name.$extension", number, first, byte(1) or (byte(2) shl 8),
            wideLinks = flags and WIDE_LINKS != 0)
    }

    /** A name's characters, spaces at the end dropped; null when any isn't one DOS allows (a capital, a digit, `_`). */
    private fun text(sector: ByteArray, at: Int, length: Int): String? {
        val chars = (0 until length).map { (sector[at + it].toInt() and 0xFF).toChar() }
        val shown = chars.joinToString("").trimEnd(' ')
        return shown.takeIf { it.all { c -> c in 'A'..'Z' || c in '0'..'9' || c == '_' } }
    }

    /** With no files, a disk is DOS 2's when its VTOC says so: an empty DOS disk, not a boot disk. */
    private fun isDos2(disk: AtariDiskImage): Boolean = disk.sector(VTOC)?.let { it[0].toInt() == DOS2_VTOC } == true

    private const val VTOC = 360
    private const val DOS2_VTOC = 2
    private const val DIRECTORY = 361
    private const val DIRECTORY_SECTORS = 8
    private const val ENTRIES_PER_SECTOR = 8
    private const val ENTRY_BYTES = 16
    private const val NAME = 5
    private const val NAME_LENGTH = 8
    private const val EXTENSION = 13
    private const val EXTENSION_LENGTH = 3
    private const val LINK_BYTES = 3
    private const val NEVER_USED = 0x00
    private const val DELETED = 0x80
    private const val IN_USE = 0x40
    private const val WIDE_LINKS = 0x04
    private const val BINARY_HEADER = 0xFF.toByte()
    /** A SAVEd BASIC program's header, seven words, and where its tables start (less LOMEM). */
    private const val BASIC_HEADER = 14
    private const val BASIC_TABLES = 0x0100
}
