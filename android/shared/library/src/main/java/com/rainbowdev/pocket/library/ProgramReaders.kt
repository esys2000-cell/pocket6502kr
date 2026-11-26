package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.fileExtension

/**
 * One machine family's [ProgramReader]s, one per disk system, each disk
 * read by the one its extension names; none for a family whose machines
 * start no disk's programs. A game asks its own machine's only
 * ([MachineReaders.of]). A [StartFile]'s type is its disk's reader's, so
 * what's asked about a file goes to that reader; a saved start keeps its
 * disk's name, so nothing more is stored.
 */
class ProgramReaders(val readers: List<ProgramReader>) {

    private val byExtension: Map<String, ProgramReader> = readers.flatMap { r -> r.extensions.map { it to r } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (extension, claimed) ->
            require(claimed.size == 1) { "Disk readers ${claimed.map { it.formats }} all read .$extension" }
            claimed.single()
        }

    /** The reader for the disk [fileName]; null when none reads it. */
    fun forDisk(fileName: String): ProgramReader? = byExtension[fileExtension(fileName)]

    /**
     * Of each disk's files ([read]: disk file name and file), the ones worth
     * offering as programs, each disk system's by its own reader, in the
     * order their disks come.
     */
    fun suggestions(read: List<Pair<String, DiskFile>>): List<ProgramSuggestion> =
        read.groupBy({ forDisk(it.first) }, { it.second })
            .flatMap { (reader, files) -> reader?.suggestions(files).orEmpty() }

    /** The readers of the [disks] (file names) that have one, each once. */
    fun forDisks(disks: List<String>): List<ProgramReader> = disks.mapNotNull(::forDisk).distinct()

    /** The disk files these read, as a sentence names them (".atr or .xfd"); null when they read none. */
    val reads: String? = readers.flatMap { it.extensions }.sorted().map { ".$it" }.takeIf { it.isNotEmpty() }
        ?.let { if (it.size < 2) it.single() else it.dropLast(1).joinToString(", ") + " or " + it.last() }

    /** START A PROGRAM can start [file]: its disk's reader starts its type. */
    fun canStart(file: StartFile): Boolean = forDisk(file.disk)?.canStart(file.type) == true

    /** How [file]'s type is shown ([ProgramReader.typeLabel]); its token when no reader reads its disk. */
    fun typeLabel(file: StartFile): String = forDisk(file.disk)?.typeLabel(file.type) ?: file.type.token

    /** What starting the [starts] directly means, each of their disks' readers' note once ([ProgramReader.directStartNote]). */
    fun directStartNotes(starts: List<StartFile>): List<String> =
        starts.mapNotNull { forDisk(it.disk) }.distinct().mapNotNull { it.directStartNote }.distinct()

    /** Why [file] may not start this way ([ProgramReader.startNote]); null when it does. */
    fun startNote(file: StartFile): String? = forDisk(file.disk)?.startNote(file.type)

    /**
     * The programs BOOT must choose from to start the disk [fileName] of
     * [files] ([ProgramReader.bootChoices]), each its name and its start;
     * null when BOOT starts the disk as it is.
     */
    fun bootChoices(fileName: String, files: List<DiskFile>): List<StartPrograms.Row>? =
        forDisk(fileName)?.bootChoices(files)?.let { choices ->
            // Each start as START A PROGRAM's rows have it (StartPrograms.startable), so a card's saved one matches.
            val starts = StartPrograms.startable(mapOf(fileName to files)).associateBy { it.file }
            choices.map { choice ->
                StartPrograms.Row(choice.title, checkNotNull(starts[choice.file]) { "${choice.file} isn't a program on $fileName" })
            }
        }

    /** The start that runs [file] as [program]: only a file [canStart] says starts is given. */
    fun start(file: StartFile, program: String): FamilyStart =
        requireNotNull(forDisk(file.disk)) { "No disk reader reads ${file.disk}" }.start(file, program)
}
