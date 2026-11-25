package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.library.Certainty
import com.rainbowdev.pocket.library.Claim
import com.rainbowdev.pocket.library.GameRules
import com.rainbowdev.pocket.library.MediaFile
import com.rainbowdev.pocket.media.ArchiveDiskNaming
import com.rainbowdev.pocket.media.ArchiveWords
import java.io.InputStream

/**
 * The C64's library ([GameRules]): no catalog, so every game is in the one
 * group and starts on the model last used; disk sets are grouped by their
 * names, as TOSEC writes them ("(Disk 1 of 2)"), with the words every
 * archive shares. Its disks' programs are [C64Programs]'s.
 */
object C64Library {

    val rules: GameRules = object : GameRules {
        override val catalogAssets = emptyList<String>()
        override val naming = ArchiveDiskNaming(ArchiveWords.COMMON)

        override fun gamesGroupFor(fileName: String): ModelGroup = C64Model.CATALOG.gamesGroup

        override fun groupNamed(machine: String): ModelGroup? = null

        override fun group(id: String) = C64Model.CATALOG.groups.firstOrNull { it.id == id }

        /**
         * A `.nib` is the C64's by nibtools' header ([C64NibblerDump]); one
         * without it isn't (an Apple II's). Any other file by its extension.
         */
        override fun recognize(file: MediaFile): List<Claim> {
            val c64 = gamesGroupFor(file.disk)
            return when {
                fileExtension(file.disk) != C64NibblerDump.EXTENSION -> listOf(Claim(c64, Certainty.BY_EXTENSION))
                C64NibblerDump.isOne(file) -> listOf(Claim(c64, Certainty.BY_SIGNATURE))
                else -> emptyList()
            }
        }

        override fun startProblem(fileName: String, open: () -> InputStream): String? = null
    }
}
