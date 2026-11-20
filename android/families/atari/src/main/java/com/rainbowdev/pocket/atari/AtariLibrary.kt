package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.library.GameRules
import com.rainbowdev.pocket.media.ArchiveDiskNaming
import com.rainbowdev.pocket.media.ArchiveWords
import java.io.InputStream
import java.nio.channels.FileChannel

/**
 * The Atari's library ([GameRules]): no catalog, so every game is in the
 * one group and starts on the model last used; disk sets are grouped by
 * their names, with the words every archive shares. It reads no disk's
 * programs yet ([AtariModel.startsPrograms]).
 */
object AtariLibrary {

    val rules: GameRules = object : GameRules {
        override val catalogAssets = emptyList<String>()
        override val naming = ArchiveDiskNaming(ArchiveWords.COMMON)

        override fun gamesGroupFor(fileName: String): ModelGroup = AtariModel.CATALOG.gamesGroup

        override fun groupNamed(machine: String): ModelGroup? = null

        override fun group(id: String) = AtariModel.CATALOG.groups.firstOrNull { it.id == id }

        override fun groupBySize(fileName: String, size: Long): ModelGroup? = null

        override fun groupByContents(fileName: String, channel: FileChannel): ModelGroup? = null

        override fun romChoices(group: ModelGroup): List<RomChoice> = emptyList()

        override fun romFile(choice: RomChoice): String = error("the Atari's ROMs are built in: it has no ROM choices")

        override fun startProblem(fileName: String, open: () -> InputStream): String? =
            if (fileExtension(fileName) == RAW_CARTRIDGE) RawCartridge.problem(open().use(RawCartridge::size)) else null
    }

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
    fun problem(bytes: Long): String? =
        if (bytes % 1024 == 0L && (bytes / 1024).toInt() in SIZES_KB) null
        else "The Atari can't tell what kind of cartridge this is: a cartridge image of " +
            "${bytes / 1024} KB isn't a size Atari cartridges came in. A .car file says its kind; " +
            "look for this game as one."
}
