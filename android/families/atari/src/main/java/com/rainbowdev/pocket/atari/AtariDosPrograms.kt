package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.library.DiskFile
import com.rainbowdev.pocket.library.FileType
import com.rainbowdev.pocket.library.ProgramReader
import com.rainbowdev.pocket.library.ProgramSuggestion
import com.rainbowdev.pocket.library.StartFile

/**
 * The Atari's disk reader: an `.atr`, `.xfd` or `.dcm`'s Atari DOS 2 directory
 * ([AtariDos]). A DOS binary (a program DOS's BINARY LOAD runs) is what
 * START A PROGRAM starts, taken off the disk and run as a program
 * ([AtariStart]). A boot disk with no DOS lists nothing; an `.atx`, almost
 * always a copy-protected boot disk, isn't read.
 */
object AtariDosPrograms : ProgramReader {
    private val PROGRAM = FileType("BIN")

    override val maxBytes = MAX_DISK_BYTES
    override val maxNameLength = NAME_AND_EXTENSION
    override val formats = "Atari DOS 2"
    override val extensions = setOf("atr", "xfd", "dcm")

    override fun files(fileName: String, bytes: ByteArray): List<DiskFile>? {
        val disk = AtariDiskImage.of(fileName, bytes) ?: return null
        return AtariDos.entries(disk)?.map { entry ->
            DiskFile(entry.name, PROGRAM.takeIf { AtariDos.read(disk, entry)?.let(AtariDos::isProgram) == true })
        }
    }

    /** Each program but DOS's own, named without its extension in title case ("STARBLZR.COM" → "Starblzr"), once per title. */
    override fun suggestions(files: List<DiskFile>): List<ProgramSuggestion> =
        files.filter { it.startType == PROGRAM && it.name !in DOS_FILES }
            .map { ProgramSuggestion(clean(it.name), it.name) }
            .distinctBy { it.title.lowercase() }

    override fun canStart(type: FileType) = type == PROGRAM

    override fun typeLabel(type: FileType) = if (type == PROGRAM) "Machine code" else type.token

    override fun startNote(type: FileType): String? =
        if (type == PROGRAM) "Runs without DOS: one that loads more from the disk may stop" else null

    override fun start(file: StartFile, program: String) = AtariStart(file.file, program)

    private fun clean(name: String): String =
        name.substringBefore('.').split('_').filter { it.isNotEmpty() }
            .joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }

    /** DOS itself and its menu: on the disk to be booted, not started. */
    private val DOS_FILES = setOf("DOS.SYS", "DUP.SYS")
    /** "FILENAME.EXT". */
    private const val NAME_AND_EXTENSION = 12
    /** The largest image read: 65535 double-density sectors, as an `.atr`'s header can count. */
    private const val MAX_DISK_BYTES = 16 + 3 * AtariDiskImage.SINGLE + (65535 - 3) * AtariDiskImage.DOUBLE
}
