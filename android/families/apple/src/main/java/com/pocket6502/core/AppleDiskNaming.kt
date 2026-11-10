package com.pocket6502.core

import com.pocket6502.disk.DiskSetMatcher
import com.pocket6502.disk.library.DiskNames
import com.rainbowdev.pocket.media.DiskNaming

/**
 * How Apple II disks are named, as on the Asimov archive: [DiskSetMatcher]
 * and [DiskNames], Kotlin copies of tools/asimov's matcher and names.
 */
object AppleDiskNaming : DiskNaming {
    override fun groups(names: List<String>) = DiskSetMatcher.groups(names)

    override fun displayTitle(fileName: String) = DiskNames.displayTitle(fileName)

    override fun tags(fileName: String) = DiskNames.tags(fileName)

    /** The words after the game's shortest title name the disk ("ultima_v_castle": Castle). */
    override fun diskLabel(fileName: String, gameFiles: List<String>) =
        DiskNames.diskLabel(fileName, gameFiles.map(DiskSetMatcher::title).minByOrNull { it.size }.orEmpty())

    override fun orderKey(label: String?, fileName: String) = DiskNames.orderKey(label, fileName)

    override fun guessBoot(disks: List<Pair<String, String?>>) = DiskNames.guessBoot(disks)

    override fun disksToOffer(current: String, names: List<String>) = DiskSetMatcher.disksToOffer(current, names)
}
