package com.rainbowdev.pocket.commodore

/**
 * A 1541 disk image's directory (`.d64`), as the C64's `LOAD"$",8` lists
 * it: track 18's chain of sectors from sector 1, eight 32-byte entries each.
 */
object D64Directory {
    /** CBM DOS's file types, by the low bits of an entry's type byte. */
    enum class Type { DEL, SEQ, PRG, USR, REL }

    /**
     * A file as the directory has it: [name] as [nameOf] shows it; [type]
     * null for a type CBM DOS hasn't got; [closed] false for a file left
     * open while it was written (a "splat" file, `*PRG`), which doesn't load.
     */
    data class Entry(val name: String, val type: Type?, val closed: Boolean)

    /** A `.d64`'s sizes: 35 or 40 tracks, each without or with its error bytes. */
    val SIZES = setOf(174_848, 175_531, 196_608, 197_376)
    val MAX_BYTES = SIZES.max()

    /** A name's length at most: the rest of its 16 bytes are shifted spaces. */
    const val MAX_NAME = 16

    /**
     * The files of the disk image [bytes], in directory order; null when it
     * isn't a `.d64`'s size. A link out of the disk or back to a sector
     * already read ends the directory there, as the 1541's own listing stops.
     */
    fun entries(bytes: ByteArray): List<Entry>? {
        if (bytes.size !in SIZES) return null
        val tracks = if (bytes.size < FORTY_TRACKS) 35 else 40
        val entries = mutableListOf<Entry>()
        val read = HashSet<Int>()
        var track = TRACK
        var sector = FIRST_SECTOR
        while (track in 1..tracks && sector < sectorsIn(track) && read.add(track * 256 + sector)) {
            val at = sectorOffset(track, sector)
            for (slot in 0 until ENTRIES_PER_SECTOR) entry(bytes, at + slot * ENTRY_BYTES)?.let(entries::add)
            track = bytes[at].toInt() and 0xFF
            sector = bytes[at + 1].toInt() and 0xFF
        }
        return entries
    }

    /** The entry at [at]; null for a free one (a file scratched, or never written). */
    private fun entry(bytes: ByteArray, at: Int): Entry? {
        val type = bytes[at + 2].toInt() and 0xFF
        if (type == SCRATCHED) return null
        val name = (0 until MAX_NAME).map { bytes[at + 5 + it].toInt() and 0xFF }.takeWhile { it != PAD }
        return Entry(nameOf(name), Type.entries.getOrNull(type and 0x0F), closed = type and CLOSED != 0)
    }

    /**
     * A name's PETSCII bytes as text: those the C64's LIST shows as
     * characters ($20 to $5F, its letters as capitals) as those, `£ ↑ ←`
     * for the three that aren't ASCII; any other (a shifted letter, a
     * graphic, a colour code) as `?`.
     */
    fun nameOf(petscii: List<Int>): String = petscii.map { byte ->
        when (byte) {
            0x5C -> '£'
            0x5E -> '↑'
            0x5F -> '←'
            in 0x20..0x5F -> byte.toChar()
            else -> '?'
        }
    }.joinToString("")

    private fun sectorsIn(track: Int) = when {
        track <= 17 -> 21
        track <= 24 -> 19
        track <= 30 -> 18
        else -> 17
    }

    private fun sectorOffset(track: Int, sector: Int) = ((1 until track).sumOf(::sectorsIn) + sector) * 256

    private const val TRACK = 18
    private const val FIRST_SECTOR = 1
    private const val ENTRIES_PER_SECTOR = 8
    private const val ENTRY_BYTES = 32
    private const val FORTY_TRACKS = 196_608
    private const val SCRATCHED = 0x00
    private const val CLOSED = 0x80
    private const val PAD = 0xA0
}
