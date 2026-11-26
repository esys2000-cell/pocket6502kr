package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.media.DiskNaming
import java.io.InputStream

/**
 * What a family says about its games in the library
 * (SHARED_MODULES_DESIGN.md 4.8): the model group a game starts on, and the
 * ROMs it can be started on. A game nothing says otherwise about is of
 * [gamesGroupFor] its disks.
 */
interface GameRules {
    /** The catalog assets that name the family's games, read as one ([DiskCatalog.of]). */
    val catalogAssets: List<String>

    /** How its disks are named: grouping and labels for disks the catalog doesn't know. */
    val naming: DiskNaming

    /**
     * These rules for a folder whose files are [folder]'s, which say whose
     * rules a file follows when there are several families': the family of
     * the machine it was recognised as (a zip: of the disk inside). One
     * family's rules are their own.
     */
    fun forFolder(folder: FolderFiles): GameRules = this

    /**
     * The group of a game nothing says otherwise about, from one of its disks'
     * names ([com.rainbowdev.pocket.core.ModelCatalog.gamesGroup] for a family's own).
     */
    fun gamesGroupFor(fileName: String): ModelGroup

    /** The group a catalog's `machine` names ("IIgs"); null for one this version doesn't know. */
    fun groupNamed(machine: String): ModelGroup?

    /** The group with [id] (as a folder's disk checks keep it); null for one this version doesn't know. */
    fun group(id: String): ModelGroup?

    /**
     * The machine the folder's file [fileName] is for (after [forFolder]:
     * as the folder's files were recognised). By default its games' group,
     * by its extension: one family's files are its own.
     */
    fun machineOf(fileName: String): FileMachine =
        gamesGroupFor(fileName).let { FileMachine.Known(it, Certainty.BY_EXTENSION, listOf(it)) }

    /**
     * Which of the family's machines [file] is for, and how sure it is
     * (MEDIA_RECOGNITION_DESIGN.md): asked only of a file more than one
     * machine's drives take. From its name and size when they say, else from
     * its bytes, read only as far as needed. Empty: it isn't the family's.
     * By default its games' group's, by its extension alone.
     */
    fun recognize(file: MediaFile): List<Claim> = listOf(Claim(gamesGroupFor(file.disk), Certainty.BY_EXTENSION))

    /**
     * Why the disk [fileName] won't start whatever the user does, read from
     * its first bytes ([open]: a new stream each call, closed by the reader),
     * for its game page; null when nothing's wrong, or it can't be read. Slow.
     */
    fun startProblem(fileName: String, open: () -> InputStream): String?
}
