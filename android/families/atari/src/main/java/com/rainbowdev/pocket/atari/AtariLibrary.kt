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
            if (fileExtension(fileName) == RAW_CARTRIDGE) RawCartridge.problem(open().use(RawCartridge::size)) else null
    }

    /** Atarimania's Atari 8-bit games, by the files in their downloads (SHARED_MODULES_DESIGN.md 15.19). */
    const val CATALOG = "atari_catalog.json"

    /** A cartridge with no header to say its type ([AtariSlots.CARTRIDGES]); a `.car` names it. */
    private const val RAW_CARTRIDGE = "rom"
}

/**
 * A raw cartridge image's type, which the core takes from its CRC, else its
 * size (libretro-atari800's `get_800_cart_type_by_kb`): an image of any
 * other size gets no cartridge at all, and a blank screen
 * (SHARED_MODULES_DESIGN.md 15.9, step 4).
 */
internal object RawCartridge {
    /** The sizes, in KB, the core takes a raw image of an unknown cartridge for. */
    private val SIZES_KB = setOf(4, 8, 16, 32, 40, 64, 128, 256, 512, 1024)

    /** The bytes in [image], read to its end, or to just past the largest cartridge. */
    fun size(image: InputStream): Long {
        val limit = SIZES_KB.max() * 1024L + 1
        var count = 0L
        val buffer = ByteArray(8192)
        while (count < limit) {
            val read = image.read(buffer, 0, minOf(buffer.size.toLong(), limit - count).toInt())
            if (read < 0) break
            count += read
        }
        return count
    }

    /** Why the Atari can't start a raw image of [bytes], or null when the core can tell its type. */
    fun problem(bytes: Long): String? {
        if (bytes % 1024 == 0L && (bytes / 1024).toInt() in SIZES_KB) return null
        val size = when {
            bytes > SIZES_KB.max() * 1024L -> "over ${SIZES_KB.max()} KB"
            bytes % 1024 == 0L -> "${bytes / 1024} KB"
            else -> "$bytes bytes"
        }
        return "The Atari can't recognise this cartridge: it's $size, which isn't a standard cartridge size. " +
            "Look for a .car version of this game instead. A .car file includes the cartridge type."
    }
}
