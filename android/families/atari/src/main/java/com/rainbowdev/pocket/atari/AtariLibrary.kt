package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.library.GameRules
import com.rainbowdev.pocket.media.ArchiveDiskNaming
import com.rainbowdev.pocket.media.ArchiveWords
import java.io.InputStream
import java.nio.channels.FileChannel

/**
 * The Atari's library ([GameRules]): every game is in the one group. Files
 * Atarimania's catalog knows (`atari_catalog.json`, by
 * tools/atarimania/build_catalog.py) are named and grouped by it, sides and
 * versions together; others by their names, with the words every archive
 * shares. A disk's programs are [AtariDosPrograms]'.
 */
object AtariLibrary {

    val rules: GameRules = object : GameRules {
        override val catalogAssets = listOf(CATALOG)
        override val naming = ArchiveDiskNaming(ArchiveWords.COMMON)

        override fun gamesGroupFor(fileName: String): ModelGroup = AtariModel.CATALOG.gamesGroup

        override fun groupNamed(machine: String): ModelGroup? = null

        override fun group(id: String) = AtariModel.CATALOG.groups.firstOrNull { it.id == id }

        override fun groupBySize(fileName: String, size: Long): ModelGroup? = null

        override fun groupByContents(fileName: String, channel: FileChannel): ModelGroup? = null


        override fun startProblem(fileName: String, open: () -> InputStream): String? =
            if (fileExtension(fileName) == RAW_CARTRIDGE) open().use(RawCartridge::problem) else null
    }

    /** Atarimania's Atari 8-bit games, by the files in their downloads (SHARED_MODULES_DESIGN.md 15.19). */
    const val CATALOG = "atari_catalog.json"

    /** A cartridge with no header to say its type ([AtariSlots.CARTRIDGES]); a `.car` names it. */
    private const val RAW_CARTRIDGE = "rom"
}

/**
 * A `.rom` cartridge image's type, which the core takes from its CRC, else
 * its size (libretro-atari800's `get_800_cart_type_by_kb`): an image of any
 * other size gets no cartridge at all, and a blank screen
 * (SHARED_MODULES_DESIGN.md 15.9, step 4). One that starts with a `.car`
 * file's header is read as one whatever its name (atari800's
 * `CARTRIDGE_Insert`), so it starts.
 */
internal object RawCartridge {
    /** The sizes, in KB, the core takes a raw image of an unknown cartridge for. */
    private val SIZES_KB = setOf(4, 8, 16, 32, 40, 64, 128, 256, 512, 1024)

    /** What a `.car` file starts with, before its type. */
    private val CAR_HEADER = "CART".toByteArray(Charsets.US_ASCII)

    val PROBLEM = "The emulator can't recognise this cartridge. It isn't a standard size and isn't " +
        "self-describing (unlike a .car file)."

    /** Why the Atari can't start [image], or null when the core can tell its type. */
    fun problem(image: InputStream): String? {
        val head = image.readUpTo(CAR_HEADER.size)
        if (head.contentEquals(CAR_HEADER)) return null
        val bytes = head.size + image.countUpTo(LARGEST - head.size)
        return if (bytes % 1024 == 0L && (bytes / 1024).toInt() in SIZES_KB) null else PROBLEM
    }

    /** Just past the largest cartridge: as far as an image is read. */
    private val LARGEST = SIZES_KB.max() * 1024L + 1

    /** Up to [count] bytes from the start, fewer if the file is shorter. */
    private fun InputStream.readUpTo(count: Int): ByteArray {
        val bytes = ByteArray(count)
        var filled = 0
        while (filled < count) {
            val read = read(bytes, filled, count - filled)
            if (read < 0) break
            filled += read
        }
        return bytes.copyOf(filled)
    }

    /** How many bytes are left, counted to the end or to [limit]. */
    private fun InputStream.countUpTo(limit: Long): Long {
        val buffer = ByteArray(8192)
        var count = 0L
        while (count < limit) {
            val read = read(buffer, 0, minOf(buffer.size.toLong(), limit - count).toInt())
            if (read < 0) break
            count += read
        }
        return count
    }
}
