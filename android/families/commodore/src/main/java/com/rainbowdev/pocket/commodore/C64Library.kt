package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.library.GameRules
import com.rainbowdev.pocket.library.ProgramReaders
import com.rainbowdev.pocket.media.ArchiveDiskNaming
import com.rainbowdev.pocket.media.ArchiveWords
import java.io.InputStream
import java.nio.channels.FileChannel

/**
 * The C64's library ([GameRules]): no catalog, so every game is in the one
 * group and starts on the model last used; disk sets are grouped by their
 * names, as TOSEC writes them ("(Disk 1 of 2)"), with the words every
 * archive shares. Its one disk reader is [C64Programs].
 */
object C64Library {

    val rules: GameRules = object : GameRules {
        override val catalogAssets = emptyList<String>()
        override val naming = ArchiveDiskNaming(ArchiveWords.COMMON)

        override fun gamesGroupFor(fileName: String): ModelGroup = C64Model.CATALOG.gamesGroup

        override fun groupNamed(machine: String): ModelGroup? = null

        override fun group(id: String) = C64Model.CATALOG.groups.firstOrNull { it.id == id }

        override fun groupBySize(fileName: String, size: Long): ModelGroup? = null

        override fun groupByContents(fileName: String, channel: FileChannel): ModelGroup? = null

        override fun romChoices(group: ModelGroup): List<RomChoice> =
            C64Model.entries.filter { it.group == group }
                .flatMap(C64Roms.catalog::choicesFor)
                .distinct()

        override fun romFile(choice: RomChoice) = C64Roms.catalog.specOf(choice).canonicalName

        override fun startProblem(fileName: String, open: () -> InputStream): String? = null
    }

    val readers = ProgramReaders(listOf(C64Programs))
}
