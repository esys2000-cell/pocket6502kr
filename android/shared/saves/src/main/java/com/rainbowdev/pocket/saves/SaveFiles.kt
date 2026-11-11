package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.ScreenGrab
import java.io.File

/**
 * A save state's own files: the machine state, its picture, and its private
 * copies of the disks (named by hash, shared between saves).
 * [AppSaveFiles] in the app; a fake in tests.
 */
interface SaveFiles {
    fun saveStatePathFor(id: String): String
    fun thumbnailPathFor(id: String): String
    /** Writes the screen [grab] as the save's picture; failures are ignored. */
    fun writeThumbnail(grab: ScreenGrab?, path: String)
    /** The save's copy of the disk with [hash]; null if it's gone. */
    fun diskCopy(hash: String): File?
    /** Keeps a copy of [disk] for saves; returns its hash. */
    fun storeDiskCopy(disk: File): String
    /** Drops disk copies no save uses any more. */
    fun pruneDiskCopies()
}
