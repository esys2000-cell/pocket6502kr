package com.pocket6502.disk.library

import com.pocket6502.core.AutoStart

/**
 * Which titles START A TITLE… offers (DISK_BROWSER_DESIGN.md, "START A
 * TITLE DIRECTLY"), from the card's titles and its disks' directories:
 *
 * 1. a title moved across from the file list in TITLES ON DISK: its saved file;
 * 2. otherwise a title whose name is exactly a file's, letters and digits only,
 *    any case (*Spy's Demise* and `SPYS DEMISE`). Only when exactly one file
 *    matches: a guess could start the wrong program.
 *
 * Only files of DOS 3.3 disks, of a type DOS can start (A, I, B, T); a file no
 * longer on the disk isn't offered.
 */
object StartTitles {

    data class Row(val title: String, val start: StartFile) {
        /** "OIL BARON · Applesoft" */
        val detail: String get() = "${start.file} · ${AutoStart.typeLabel(start.type)}"
    }

    /** [directories]: each readable disk's file name → its directory. */
    fun rows(
        titles: List<String>,
        saved: Map<String, StartFile>,
        directories: Map<String, List<DiskDirectory.Entry>>
    ): List<Row> {
        // Startable files, by disk (lower case) and by name.
        val startable = directories.entries.associate { (disk, entries) ->
            disk.lowercase() to entries.filter { it.dos33 && AutoStart.canStart(it.type) }
        }
        val byKey = startable.flatMap { (disk, entries) -> entries.map { disk to it } }
            .groupBy { DiskDirectory.matchKey(it.second.name) }
        return titles.mapNotNull { title ->
            val own = saved[title]
            if (own != null) {
                val entry = startable[own.disk]?.firstOrNull { it.name == own.file } ?: return@mapNotNull null
                return@mapNotNull Row(title, own.copy(type = entry.type!!))
            }
            val key = DiskDirectory.matchKey(title)
            if (key.isEmpty()) return@mapNotNull null
            val match = byKey[key]?.singleOrNull() ?: return@mapNotNull null
            Row(title, StartFile(match.first, match.second.name, match.second.type!!))
        }
    }
}
