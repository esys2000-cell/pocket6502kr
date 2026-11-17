package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.DiskNames
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.media.DiskNaming
import java.io.InputStream
import java.nio.channels.FileChannel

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
     * These rules for a folder whose files hold [disks]' disks, which say
     * whose rules a file follows when there are several families' (a zip is
     * the family's of the disk inside). One family's rules are their own.
     */
    fun forDisks(disks: DiskNames): GameRules = this

    /**
     * The group of a game nothing says otherwise about, from one of its disks'
     * names ([com.rainbowdev.pocket.core.ModelCatalog.gamesGroup] for a family's own).
     */
    fun gamesGroupFor(fileName: String): ModelGroup

    /** The group a catalog's `machine` names ("IIgs"); null for one this version doesn't know. */
    fun groupNamed(machine: String): ModelGroup?

    /** The group with [id] (as a folder's disk checks keep it); null for one this version doesn't know. */
    fun group(id: String): ModelGroup?

    /** The group of a disk the catalog doesn't know, from its name and [size] (-1: unknown) alone; null when they don't say. */
    fun groupBySize(fileName: String, size: Long): ModelGroup?

    /**
     * The same, from what's on the disk, read through [channel] (opened and
     * closed by the caller); null when it doesn't say or can't be read. Slow.
     */
    fun groupByContents(fileName: String, channel: FileChannel): ModelGroup?

    /** The ROMs a game of [group] can be started on, in AUTO's order; empty when there's no choice. */
    fun romChoices(group: ModelGroup): List<RomChoice>

    /** [choice]'s file in the ROM folder ([romChoices]'s). */
    fun romFile(choice: RomChoice): String

    /**
     * Why the disk [fileName] won't start whatever the user does, read from
     * its first bytes ([open]: a new stream each call, closed by the reader),
     * for its game page; null when nothing's wrong, or it can't be read. Slow.
     */
    fun startProblem(fileName: String, open: () -> InputStream): String?

    /** [group]'s ROM choice with [label] (as the catalog and edits keep it); null for none, or one this version doesn't know. */
    fun romChoice(group: ModelGroup, label: String?): RomChoice? =
        label?.let { romChoices(group).firstOrNull { choice -> choice.label == it } }
}
