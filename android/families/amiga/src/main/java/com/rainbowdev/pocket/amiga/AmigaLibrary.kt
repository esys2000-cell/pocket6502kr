package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.library.GameRules
import com.rainbowdev.pocket.media.ArchiveDiskNaming
import com.rainbowdev.pocket.media.ArchiveWords
import java.io.InputStream
import java.nio.channels.FileChannel

/**
 * The Amiga's library ([GameRules]): every game is in the one group, named
 * and grouped by its files' names, with the words every archive shares
 * ("Disk 1", "(4am crack)"); no catalog yet.
 */
object AmigaLibrary {
    val rules: GameRules = object : GameRules {
        override val catalogAssets = emptyList<String>()
        override val naming = ArchiveDiskNaming(ArchiveWords.COMMON)

        override fun gamesGroupFor(fileName: String): ModelGroup = AmigaModel.CATALOG.gamesGroup

        override fun groupNamed(machine: String): ModelGroup? = null

        override fun group(id: String) = AmigaModel.CATALOG.groups.firstOrNull { it.id == id }

        override fun groupBySize(fileName: String, size: Long): ModelGroup? = null

        override fun groupByContents(fileName: String, channel: FileChannel): ModelGroup? = null

        override fun startProblem(fileName: String, open: () -> InputStream): String? = null
    }
}
