package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.library.GameRules
import com.rainbowdev.pocket.media.ArchiveDiskNaming
import com.rainbowdev.pocket.media.ArchiveWords
import java.io.InputStream

/**
 * The Amiga's library ([GameRules]): a WHDLoad game the A1200s', any other
 * the A500s' ([gamesGroupFor]). Files the catalog knows ([CATALOG]) are
 * named and grouped by it, a game's disks and versions together; others by
 * their names, with the words every archive shares ("Disk 1", "(4am crack)").
 */
object AmigaLibrary {
    val rules: GameRules = object : GameRules {
        override val catalogAssets = listOf(CATALOG)
        override val naming = ArchiveDiskNaming(ArchiveWords.COMMON)

        /** A WHDLoad game the A1200s' (only they start it); any other file the A500s', which the A1200s run too. */
        override fun gamesGroupFor(fileName: String): ModelGroup =
            if (fileExtension(fileName) in AmigaSlots.WHDLOAD_GAMES) AmigaModel.A1200_GROUP else AmigaModel.A500_GROUP

        override fun groupNamed(machine: String): ModelGroup? = null

        override fun group(id: String) = AmigaModel.CATALOG.groups.firstOrNull { it.id == id }

        override fun startProblem(fileName: String, open: () -> InputStream): String? = null
    }

    /**
     * WHDownload's WHDLoad games and Amiga 500 Archive's floppy games, by
     * their files (tools/amiga/build_catalog.py, notes AMIGA_ONLINE_DESIGN.md).
     */
    const val CATALOG = "amiga_catalog.json"
}
