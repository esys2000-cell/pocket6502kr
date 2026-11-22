package com.rainbowdev.pocket.library

/**
 * PROGRAMS ON DISK's list, without the screen (DISK_BROWSER_DESIGN.md
 * section 5). Each [Row] is a program's name and the file START A PROGRAM
 * starts it from, together, so moving, renaming or removing a program can
 * never leave its file behind. Immutable: every change returns a new editor.
 */
data class ProgramsEditor(
    val rows: List<Row>,
    /** The rows when the screen opened: SAVE does nothing when they're the same. */
    private val atOpen: List<Row> = rows
) {
    /** [file] is null for a typed program, or one not linked to a file. */
    data class Row(val name: String, val file: StartFile? = null)

    val names: List<String> get() = rows.map { it.name }
    val full: Boolean get() = rows.size >= MAX_PROGRAMS
    val changed: Boolean get() = rows != atOpen

    /**
     * Adds [text] (trimmed, cut to [MAX_NAME_LENGTH]) unless it's blank, already
     * there (see [sameProgram]: "Beach-head" is "Beach Head"), or the list is full.
     */
    fun add(text: String, file: StartFile? = null): ProgramsEditor {
        val name = text.trim().take(MAX_NAME_LENGTH)
        if (name.isEmpty() || full || rows.any { sameProgram(it.name, name) }) return this
        return copy(rows = rows + Row(name, file))
    }

    /** A file from the disk pane: its file comes along. */
    fun addFromDisk(name: String, files: DiskFiles): ProgramsEditor =
        add(name, (files as? DiskFiles.Listed)?.sources?.get(name))

    /** Typing in a program's box: it keeps its file. */
    fun rename(i: Int, text: String): ProgramsEditor =
        update(i) { it.copy(name = text.take(MAX_NAME_LENGTH)) }

    /** ▲ / ▼: swaps program [i] with [j]. */
    fun move(i: Int, j: Int): ProgramsEditor {
        if (i !in rows.indices || j !in rows.indices) return this
        return copy(rows = rows.toMutableList().apply { add(j, removeAt(i)) })
    }

    /** ✕: a file from the disk shows in the disk pane again. */
    fun remove(i: Int): ProgramsEditor =
        if (i in rows.indices) copy(rows = rows.filterIndexed { k, _ -> k != i }) else this

    /** The file picked for program [i] in the link dialog. */
    fun link(i: Int, file: StartFile): ProgramsEditor = update(i) { it.copy(file = file) }

    /** The line under program [i]: its file, found by name, or what's wrong. */
    fun linkOf(i: Int, startable: List<StartFile>): StartPrograms.Link? =
        rows.getOrNull(i)?.let { StartPrograms.link(it.name.trim(), it.file, startable) }

    /**
     * The disk pane: the disk's programs that aren't on the card yet. One is on
     * the card when a program uses its file (moved across, picked, or found by
     * name: the same answer as the program's ✓, [linkOf]) or has its name
     * ([sameProgram], the check [add] makes). So whatever is listed can be added.
     */
    fun notOnCard(files: DiskFiles, startable: List<StartFile>): List<String> {
        val listed = files as? DiskFiles.Listed ?: return emptyList()
        val used = rows.indices.mapNotNull { i ->
            when (val link = linkOf(i, startable)) {
                is StartPrograms.Link.Saved -> link.file
                is StartPrograms.Link.ByName -> link.file
                else -> null
            }
        }
        return listed.names.filter { name ->
            val source = listed.sources[name]
            rows.none { sameProgram(it.name, name) } && (source == null || used.none { it.sameFile(source) })
        }
    }

    /**
     * What SAVE keeps: the list (null when it's the catalog's own list again,
     * so no edit is kept) and the file of each program that has one.
     */
    fun toSave(catalog: List<String>): Saved {
        val files = rows.mapNotNull { r -> r.file?.let { r.name.trim().take(MAX_NAME_LENGTH) to it } }
            .filter { it.first.isNotEmpty() }.toMap()
        val list = rows.map { it.name.trim() }.filter { it.isNotEmpty() }
        return Saved(if (list == catalog) null else list, files)
    }

    data class Saved(val programs: List<String>?, val files: Map<String, StartFile>)

    private fun StartFile.sameFile(other: StartFile) = disk.equals(other.disk, ignoreCase = true) && file == other.file

    private fun update(i: Int, change: (Row) -> Row): ProgramsEditor =
        if (i in rows.indices) copy(rows = rows.toMutableList().apply { set(i, change(get(i))) }) else this

    companion object {
        /** At most this many programs on one card. */
        const val MAX_PROGRAMS = LibraryEdits.MAX_PROGRAMS
        /** Longest name you can type for a program: RENAME's limit. */
        const val MAX_NAME_LENGTH = LibraryEdits.MAX_TITLE_CHARS

        /**
         * Two names are the same program when they match the way START A PROGRAM
         * matches a file ([StartPrograms.matchKey]: letters and digits, any case).
         * Names with no letters or digits compare as typed, ignoring case.
         */
        fun sameProgram(a: String, b: String): Boolean {
            val ka = StartPrograms.matchKey(a)
            val kb = StartPrograms.matchKey(b)
            return if (ka.isEmpty() || kb.isEmpty()) a.trim().equals(b.trim(), ignoreCase = true) else ka == kb
        }

        /** The card's programs as the screen opens, each with its saved file. */
        fun open(programs: List<String>, saved: Map<String, StartFile>): ProgramsEditor =
            ProgramsEditor(programs.map { it.take(MAX_NAME_LENGTH) }.take(MAX_PROGRAMS).map { Row(it, saved[it]) })
    }
}

/** What the card's disks gave PROGRAMS ON DISK: still reading, its suggestions, or why there are none. */
sealed interface DiskFiles {
    data object Reading : DiskFiles
    /** [names] the cleaned suggestions; [sources] which file each came from, when it can be started. */
    data class Listed(val names: List<String>, val sources: Map<String, StartFile> = emptyMap()) : DiskFiles
    /**
     * None of the card's files is a disk the game's machine is read from (a
     * tape, a cartridge, a `.g64`): [reads] is the disk files it reads
     * (".d64", [ProgramReaders.reads]); null when that machine's disks aren't read.
     */
    data class NotRead(val reads: String?) : DiskFiles
    /**
     * The card's disks were tried and gave no programs: copy-protected, too
     * large (a hard disk), or not the [formats] their readers know ("DOS 3.3 / ProDOS").
     */
    data class Unreadable(val formats: String) : DiskFiles
    /**
     * The card's disks were read, and their readers offer nothing as a
     * program: an empty disk, or one game whose other files are its data
     * (a reader that offers only what starts by itself). BOOT starts it;
     * START A PROGRAM has nothing to offer.
     */
    data object NothingToStart : DiskFiles
}

/** The card's disks, read: the disk pane's [files] and every file START A PROGRAM could start. */
data class DisksRead(val files: DiskFiles, val startable: List<StartFile>) {
    companion object {
        /**
         * From each disk that could be read, its directory ([read]: by disk
         * file name; a two-sided compilation has programs on both sides), with
         * each disk system's suggestions ([ProgramReaders.suggestions]).
         * Suggestions only; the user's list is the answer. [disks] are the
         * card's files, [programs] its own machine's readers: with none of
         * them reading any of [disks], it says what they read instead.
         */
        fun from(disks: List<String>, read: Map<String, List<DiskFile>>, programs: ProgramReaders): DisksRead {
            val startable = StartPrograms.startable(read)
            val files = read.flatMap { (disk, list) -> list.map { disk to it } }
            val suggested = programs.suggestions(files)
            val byName = files.associateBy({ it.second.name }, { it })
            // A file START A PROGRAM can start: remember it for the program.
            val sources = suggested.mapNotNull { suggestion ->
                val (disk, f) = byName[suggestion.file] ?: return@mapNotNull null
                val type = f.startType ?: return@mapNotNull null
                suggestion.title to StartFile(disk.lowercase(), f.name, type)
            }.toMap()
            val readers = programs.forDisks(disks)
            val shown = when {
                readers.isEmpty() -> DiskFiles.NotRead(programs.reads)
                read.isEmpty() -> DiskFiles.Unreadable(readers.joinToString(" / ") { it.formats })
                suggested.isEmpty() -> DiskFiles.NothingToStart
                else -> DiskFiles.Listed(suggested.map(ProgramSuggestion::title), sources)
            }
            return DisksRead(shown, startable)
        }
    }
}
