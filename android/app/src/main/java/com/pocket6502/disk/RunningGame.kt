package com.pocket6502.disk

import com.pocket6502.roms.IigsRom

/**
 * The game that's running: the one last started by BOOT, RESET or loading a
 * save, as opposed to whatever disk is in D1 right now. Swapping disks with
 * the D1/D2/HD buttons doesn't change it, as on a real Apple II, where a new
 * floppy in the drive doesn't change the program in memory.
 *
 * [title] is the card title when the game was booted from a card; without one
 * the name comes from [bootDisk]. [disks] are the file names of the game's
 * disks (its card), so its own disks can be told from another game's.
 *
 * [iigsRom] is the IIgs ROM it runs on. Booted from a card, it's the card's
 * choice (null: AUTO); once the machine has started, it's the ROM it started
 * on. RESET keeps it, and a save records it, so the game comes back on the
 * ROM it was saved with.
 */
data class RunningGame(
    val title: String?,
    val bootDisk: String,
    val bootPath: String?,
    val disks: Set<String> = emptySet(),
    val iigsRom: IigsRom? = null
) {
    val displayName: String
        get() = title ?: displayName(bootDisk)

    /** True when [fileName] is one of this game's disks. */
    fun owns(fileName: String): Boolean =
        fileName == bootDisk || fileName in disks

    companion object {
        /** "Ultima_V.dsk" -> "Ultima V", as the save list has always shown it. */
        fun displayName(fileName: String): String =
            fileName.substringBeforeLast('.').replace('_', ' ')

        /**
         * What a cold boot or RESET starts: the hard disk if there is one (slot
         * 7 boots first), else the game's floppy [gameDisk] (D1's, or D2's on
         * the IIgs when the System disk in D1 starts it). Keeps [current] (and
         * its card title) when that disk is one of its own; null when there's
         * nothing to boot. Another game's disk keeps [current]'s IIgs ROM: the
         * machine starting again from its drives stays on the ROM it's on.
         */
        fun fromDrives(
            hdDisk: String?, hdPath: String?,
            gameDisk: String?, gamePath: String?,
            current: RunningGame?
        ): RunningGame? {
            val (name, path) = if (hdDisk != null) hdDisk to hdPath else (gameDisk ?: return null) to gamePath
            current?.takeIf { it.owns(name) }?.let { return it }
            return RunningGame(title = null, bootDisk = name, bootPath = path, iigsRom = current?.iigsRom)
        }

        /** The game a save was made from; older saves (no boot disk recorded) use [fallback]. */
        fun fromBookmark(bookmark: GameBookmark, fallback: () -> RunningGame?): RunningGame? {
            val boot = bookmark.bootDisk ?: return fallback()
            return RunningGame(bookmark.gameTitle, boot, bookmark.bootPath, bookmark.gameDisks.orEmpty().toSet(),
                IigsRom.fromLabel(bookmark.iigsRom))
        }
    }
}
