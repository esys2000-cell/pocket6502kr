package com.rainbowdev.pocket.media

/**
 * How a family's disks are named in folders, from file names alone
 * (SHARED_MODULES_DESIGN.md 4.8): which disks are one game's, and readable
 * titles and labels for disks the catalog doesn't know. Labels are the
 * naming's own ("Disk 2", "Side B", "Program"), so it also orders them and
 * guesses which one boots.
 */
interface DiskNaming {
    /** The folder's [names] as games: each group is the indices of one game's disks. */
    fun groups(names: List<String>): List<List<Int>>

    /** A readable title from one file name: "The Bard's Tale I". */
    fun displayTitle(fileName: String): String

    /** What was in brackets, minus disk markers and flags: "4am crack", "1988", "Origin". */
    fun tags(fileName: String): List<String>

    /** [fileName]'s label among one game's [gameFiles] ("Disk 2", "Side B", "Program"), or null. */
    fun diskLabel(fileName: String, gameFiles: List<String>): String?

    /** Sort key for one game's disks by their [label]s: "Disk 2" before "Disk 10", "Side A" before "Side B". */
    fun orderKey(label: String?, fileName: String): String

    /** The disk most likely to boot of [disks] (file name to label); null for none. */
    fun guessBoot(disks: List<Pair<String, String?>>): String?

    /** The disks of [names] to offer in place of [current]: its game's others, else all, closest first. */
    fun disksToOffer(current: String, names: List<String>): List<String>
}
