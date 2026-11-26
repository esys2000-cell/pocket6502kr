package com.rainbowdev.pocket.library

/**
 * Which programs START A PROGRAM offers (DISK_BROWSER_DESIGN.md, "START A
 * TITLE DIRECTLY"), from the card's programs and its disks' directories:
 *
 * 1. a program moved across from the file list in PROGRAMS, or linked
 *    to a file there: its saved file;
 * 2. otherwise a program whose name is exactly a file's, letters and digits only,
 *    any case (*Spy's Demise* and `SPYS DEMISE`). Only when exactly one file
 *    matches: a guess could start the wrong program.
 *
 * Only files their disk's [ProgramReader] can start ([DiskFile.startType]);
 * a file no longer on the disk isn't offered.
 */
object StartPrograms {

    data class Row(val program: String, val start: StartFile) {
        /** "OIL BARON · Applesoft BASIC"; "HAUNTED HOUSE · Integer BASIC · won't start directly" */
        fun detail(programs: ProgramReaders): String = buildString {
            append("${start.file} · ${programs.typeLabel(start)}")
            if (programs.startNote(start) != null) append(" · won't start directly")
        }
    }

    /** How a program finds its file: what PROGRAMS shows under it, and what START A PROGRAM uses. */
    sealed interface Link {
        /** Saved for the program (moved across from the disk, or linked): kept when the program is renamed. */
        data class Saved(val file: StartFile) : Link
        /** Its saved file is no longer on the card's disks: not offered. */
        data class Gone(val file: StartFile) : Link
        /** Found by its name only: renaming the program loses it. */
        data class ByName(val file: StartFile) : Link
        /** Several files have its name: not offered until one is picked. */
        data class Several(val files: List<StartFile>) : Link
        data object None : Link
    }

    /**
     * How START A PROGRAM compares a program with a file name: letters and
     * digits only, any case ("Spy's Demise" and "SPYS DEMISE" are the same).
     */
    fun matchKey(text: String): String = text.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }

    /** The files START A PROGRAM can start; [directories] by disk file name. */
    fun startable(directories: Map<String, List<DiskFile>>): List<StartFile> =
        directories.flatMap { (disk, files) ->
            files.mapNotNull { f -> f.startType?.let { StartFile(disk.lowercase(), f.name, it) } }
        }

    fun link(program: String, saved: StartFile?, startable: List<StartFile>): Link {
        if (saved != null) {
            val found = startable.firstOrNull { it.disk.equals(saved.disk, ignoreCase = true) && it.file == saved.file }
            return if (found != null) Link.Saved(found) else Link.Gone(saved)
        }
        val key = matchKey(program)
        if (key.isEmpty()) return Link.None
        val matches = startable.filter { matchKey(it.file) == key }
        return when (matches.size) {
            0 -> Link.None
            1 -> Link.ByName(matches[0])
            else -> Link.Several(matches)
        }
    }

    /**
     * BOOT's question ([ProgramReaders.bootChoices]): [choices], each named as
     * the card's PROGRAMS name it ([rows] of [programs], [saved], [directories]),
     * else as its reader names it.
     */
    fun bootRows(
        choices: List<Row>,
        programs: List<String>,
        saved: Map<String, StartFile>,
        directories: Map<String, List<DiskFile>>
    ): List<Row> {
        val named = rows(programs, saved, directories).associateBy { it.start }
        return choices.map { named[it.start] ?: it }
    }

    /** [directories]: each readable disk's file name → its directory. */
    fun rows(
        programs: List<String>,
        saved: Map<String, StartFile>,
        directories: Map<String, List<DiskFile>>
    ): List<Row> {
        val files = startable(directories)
        return programs.mapNotNull { program ->
            when (val l = link(program, saved[program], files)) {
                is Link.Saved -> Row(program, l.file)
                is Link.ByName -> Row(program, l.file)
                else -> null
            }
        }
    }

    /**
     * For the link picker: the files whose names are closest to [program] first
     * (a file's name inside the program's, or the other way round: *Robotron
     * 2084* and `ROBOTRON`), then the rest in catalog order. Nothing is picked
     * for the user.
     */
    fun pickerOrder(program: String, startable: List<StartFile>): List<StartFile> {
        val key = matchKey(program)
        if (key.isEmpty()) return startable
        val (close, rest) = startable.partition {
            val k = matchKey(it.file)
            k.isNotEmpty() && (key.contains(k) || k.contains(key))
        }
        return close + rest
    }
}
