package com.pocket6502.disk.library

import com.pocket6502.core.AutoStart

/**
 * Which titles START A TITLE… offers (DISK_BROWSER_DESIGN.md, "START A
 * TITLE DIRECTLY"), from the card's titles and its disks' directories:
 *
 * 1. a title moved across from the file list in TITLES ON DISK, or linked
 *    to a file there: its saved file;
 * 2. otherwise a title whose name is exactly a file's, letters and digits only,
 *    any case (*Spy's Demise* and `SPYS DEMISE`). Only when exactly one file
 *    matches: a guess could start the wrong program.
 *
 * Only files of DOS 3.3 disks, of a type DOS can start (A, I, B, T); a file no
 * longer on the disk isn't offered.
 */
object StartTitles {

    data class Row(val title: String, val start: StartFile) {
        /** "OIL BARON · Applesoft BASIC"; "HAUNTED HOUSE · Integer BASIC · won't start directly" */
        val detail: String get() = buildString {
            append("${start.file} · ${AutoStart.typeLabel(start.type)}")
            if (!AutoStart.startsDirectly(start.type)) append(" · won't start directly")
        }
    }

    /** How a title finds its file: what TITLES ON DISK shows under it, and what START A TITLE… uses. */
    sealed interface Link {
        /** Saved for the title (moved across from the disk, or linked): kept when the title is renamed. */
        data class Saved(val file: StartFile) : Link
        /** Its saved file is no longer on the card's disks: not offered. */
        data class Gone(val file: StartFile) : Link
        /** Found by its name only: renaming the title loses it. */
        data class ByName(val file: StartFile) : Link
        /** Several files have its name: not offered until one is picked. */
        data class Several(val files: List<StartFile>) : Link
        data object None : Link
    }

    /** The files START A TITLE… can start: DOS 3.3, of a type DOS starts (A, I, B, T); [directories] by disk file name. */
    fun startable(directories: Map<String, List<DiskDirectory.Entry>>): List<StartFile> =
        directories.flatMap { (disk, entries) ->
            entries.filter { it.dos33 && AutoStart.canStart(it.type) }
                .map { StartFile(disk.lowercase(), it.name, it.type!!) }
        }

    fun link(title: String, saved: StartFile?, startable: List<StartFile>): Link {
        if (saved != null) {
            val found = startable.firstOrNull { it.disk.equals(saved.disk, ignoreCase = true) && it.file == saved.file }
            return if (found != null) Link.Saved(found) else Link.Gone(saved)
        }
        val key = DiskDirectory.matchKey(title)
        if (key.isEmpty()) return Link.None
        val matches = startable.filter { DiskDirectory.matchKey(it.file) == key }
        return when (matches.size) {
            0 -> Link.None
            1 -> Link.ByName(matches[0])
            else -> Link.Several(matches)
        }
    }

    /** [directories]: each readable disk's file name → its directory. */
    fun rows(
        titles: List<String>,
        saved: Map<String, StartFile>,
        directories: Map<String, List<DiskDirectory.Entry>>
    ): List<Row> {
        val files = startable(directories)
        return titles.mapNotNull { title ->
            when (val l = link(title, saved[title], files)) {
                is Link.Saved -> Row(title, l.file)
                is Link.ByName -> Row(title, l.file)
                else -> null
            }
        }
    }

    /**
     * For the link picker: the files whose names are closest to [title] first
     * (a file's name inside the title's, or the other way round: *Robotron
     * 2084* and `ROBOTRON`), then the rest in catalog order. Nothing is picked
     * for the user.
     */
    fun pickerOrder(title: String, startable: List<StartFile>): List<StartFile> {
        val key = DiskDirectory.matchKey(title)
        if (key.isEmpty()) return startable
        val (close, rest) = startable.partition {
            val k = DiskDirectory.matchKey(it.file)
            k.isNotEmpty() && (key.contains(k) || k.contains(key))
        }
        return close + rest
    }
}
