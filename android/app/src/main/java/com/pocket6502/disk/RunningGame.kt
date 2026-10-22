package com.pocket6502.disk

/**
 * The game that's running: the one last started by BOOT, RESET or loading a
 * save, as opposed to whatever disk is in D1 right now. Swapping disks with
 * the D1/D2/HD buttons doesn't change it, as on a real Apple II, where a new
 * floppy in the drive doesn't change the program in memory.
 *
 * [title] is the card title when the game was booted from a card; without one
 * the name comes from [bootDisk]. [disks] are the file names of the game's
 * disks (its card), so its own disks can be told from another game's.
 */
data class RunningGame(
    val title: String?,
    val bootDisk: String,
    val bootPath: String?,
    val disks: Set<String> = emptySet()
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
    }
}
