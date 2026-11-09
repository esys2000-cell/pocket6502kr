package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.media.DiskFormats

/**
 * A family's [ProgramReader]s, one per disk system, each disk read by the
 * one its extension names. A [StartFile]'s type is its disk's reader's, so
 * what's asked about a file goes to that reader; a saved start keeps its
 * disk's name, so nothing more is stored.
 */
class ProgramReaders(private val readers: List<ProgramReader>) {

    init {
        require(readers.isNotEmpty()) { "A family reads at least one disk system" }
    }

    private val byExtension: Map<String, ProgramReader> = readers.flatMap { r -> r.extensions.map { it to r } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (extension, claimed) ->
            require(claimed.size == 1) { "Disk readers ${claimed.map { it.formats }} all read .$extension" }
            claimed.single()
        }

    /** The reader for the disk [fileName]; null when none reads it. */
    fun forDisk(fileName: String): ProgramReader? = byExtension[DiskFormats.extension(fileName)]

    /**
     * Of each disk's files ([read]: disk file name and file), the ones worth
     * offering as programs, each disk system's by its own reader, in the
     * order their disks come.
     */
    fun suggestions(read: List<Pair<String, DiskFile>>): List<ProgramSuggestion> =
        read.groupBy({ forDisk(it.first) }, { it.second.name })
            .flatMap { (reader, names) -> reader?.suggestions(names).orEmpty() }

    /** The disk formats the [disks] would be read as, for "not DOS 3.3 / ProDOS"; every one when none is read. */
    fun formats(disks: List<String>): String {
        val ofDisks = disks.mapNotNull(::forDisk).distinct()
        return ofDisks.ifEmpty { readers }.joinToString(" / ") { it.formats }
    }

    /** START A PROGRAM can start [file]: its disk's reader starts its type. */
    fun canStart(file: StartFile): Boolean = forDisk(file.disk)?.canStart(file.type) == true

    /** How [file]'s type is shown ([ProgramReader.typeLabel]); its token when no reader reads its disk. */
    fun typeLabel(file: StartFile): String = forDisk(file.disk)?.typeLabel(file.type) ?: file.type.token

    /** Why [file] may not start this way ([ProgramReader.startNote]); null when it does. */
    fun startNote(file: StartFile): String? = forDisk(file.disk)?.startNote(file.type)

    /** The start that runs [file] as [program]: only a file [canStart] says starts is given. */
    fun start(file: StartFile, program: String): FamilyStart =
        requireNotNull(forDisk(file.disk)) { "No disk reader reads ${file.disk}" }.start(file, program)
}
