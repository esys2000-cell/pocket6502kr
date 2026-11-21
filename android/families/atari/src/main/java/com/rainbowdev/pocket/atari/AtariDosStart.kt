package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.SectorRead

/**
 * START A PROGRAM through a disk's own DOS (SHARED_MODULES_DESIGN.md 15.18).
 * Once it has booted, DOS 2 loads and runs the file its DOS.SYS names,
 * "D1:AUTORUN.SYS⏎", when the disk has it: on a compilation, the menu. The
 * sectors here hold another name there, read by D1 in place of its own
 * ([SectorRead]), so DOS loads the program chosen, staying in for it, and
 * the disk itself never changes.
 */
internal class AtariDosStart private constructor(
    private val disk: AtariDiskImage,
    /** Each byte of DOS.SYS's start name, where it is on the disk: its sector and its place in it. */
    private val name: List<Place>,
    private val files: Set<String>
) {
    private data class Place(val sector: Int, val at: Int)

    /** The sectors that have DOS load [file] (as its directory names it, "SECOND.COM") once it's booted. */
    fun loading(file: String): List<SectorRead> = naming("D:$file")

    /**
     * The sectors that have DOS load nothing once it's booted, so the Atari
     * goes on to BASIC's READY (or DOS's menu); null on the one disk that
     * has the file named for none.
     */
    fun loadingNothing(): List<SectorRead>? = if (NO_FILE in files) null else naming("D:$NO_FILE")

    /** The sectors holding [file]'s name in place of DOS's own, each whole. */
    private fun naming(file: String): List<SectorRead> {
        val bytes = file.toByteArray(Charsets.US_ASCII) + EOL
        require(bytes.size <= name.size) { "$file is longer than DOS.SYS's start name" }
        val changed = LinkedHashMap<Int, ByteArray>()
        bytes.forEachIndexed { i, byte ->
            val place = name[i]
            changed.getOrPut(place.sector) { requireNotNull(disk.sector(place.sector)) }[place.at] = byte
        }
        return changed.map { (sector, read) -> SectorRead(DRIVE_1, sector, read) }
    }

    companion object {
        /** [disk]'s DOS as START A PROGRAM starts through it; null when it has no DOS.SYS naming a start file. */
        fun of(disk: AtariDiskImage): AtariDosStart? {
            val entries = AtariDos.entries(disk) ?: return null
            val dos = entries.firstOrNull { it.name == DOS_SYS } ?: return null
            val places = AtariDos.sectors(disk, dos)?.flatMap { sector -> (0 until sector.used).map { Place(sector.number, it) } }
                ?: return null
            val bytes = AtariDos.read(disk, dos) ?: return null
            val at = indexOf(bytes, START_NAME).takeIf { it >= 0 } ?: return null
            return AtariDosStart(disk, places.subList(at, at + START_NAME.size), entries.mapTo(HashSet()) { it.name })
        }

        private fun indexOf(bytes: ByteArray, wanted: ByteArray): Int =
            (0..bytes.size - wanted.size).firstOrNull { at -> wanted.indices.all { bytes[at + it] == wanted[it] } } ?: -1

        private const val DOS_SYS = "DOS.SYS"
        private val EOL = AtariKeyTable.EOL.toByte()
        /** What DOS 2.0S and 2.5 load once booted, as DOS.SYS names it: drive, name, end of line. */
        private val START_NAME = "D1:AUTORUN.SYS".toByteArray(Charsets.US_ASCII) + EOL
        /** A name for DOS to find nothing by: no such file, so it loads none. */
        private const val NO_FILE = "NOSTART"
        /** The core's first drive, D1. */
        private const val DRIVE_1 = 1
    }
}
