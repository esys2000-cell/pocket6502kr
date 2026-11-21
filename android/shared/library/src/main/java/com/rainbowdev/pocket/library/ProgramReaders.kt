package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.fileExtension

/**
 * [ProgramReader]s, one per disk system, each disk read by the one its
 * extension names; each family's own ([Family]), none for a family whose
 * machines start no disk's programs. A [StartFile]'s type is its disk's
 * reader's, so what's asked about a file goes to that reader; a saved
 * start keeps its disk's name, so nothing more is stored.
 */
class ProgramReaders(private val families: List<Family>) {

    /** One family's [readers] (empty when it reads none), for the games of its [groups]. */
    class Family(val groups: List<ModelGroup>, val readers: List<ProgramReader>)

    val readers: List<ProgramReader> = families.flatMap { it.readers }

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

    /**
     * What a game of [group] can have its programs read from, as the user
     * knows it ("1541 DOS (.d64)"): its own family's disk systems only;
     * null when its family reads none.
     */
    fun readsFor(group: ModelGroup): String? =
        families.firstOrNull { group in it.groups }?.readers?.takeIf { it.isNotEmpty() }
            ?.joinToString(" / ") { r -> "${r.formats} (${r.extensions.sorted().joinToString { ".$it" }})" }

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
