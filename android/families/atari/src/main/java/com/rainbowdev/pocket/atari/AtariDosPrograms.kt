package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.library.DiskFile
import com.rainbowdev.pocket.library.FileType
import com.rainbowdev.pocket.library.ProgramReader
import com.rainbowdev.pocket.library.ProgramSuggestion
import com.rainbowdev.pocket.library.StartFile

/**
 * The Atari's disk reader: an `.atr`, `.xfd` or `.dcm`'s Atari DOS 2 directory
 * ([AtariDos]). START A PROGRAM starts a DOS binary (a program DOS's
 * BINARY LOAD runs) through the disk's DOS when it can ([AtariDosStart]),
 * else taken off the disk and run without it ([AtariProgramStart]). A boot
 * disk with no DOS lists nothing; an `.atx`, almost always a copy-protected
 * boot disk, isn't read.
 */
object AtariDosPrograms : ProgramReader {
    /** Machine code, loaded by the disk's own DOS. */
    private val PROGRAM = FileType("BIN")
    /** Machine code on a disk whose DOS can't be started through: run off the disk without DOS. */
    private val PROGRAM_WITHOUT_DOS = FileType("BIN_NO_DOS")

    override val maxBytes = MAX_DISK_BYTES
    override val maxNameLength = NAME_AND_EXTENSION
    override val formats = "Atari DOS 2"
    override val directStartNote: String? = ProgramReader.SKIPS_THE_MENU
    override val extensions = setOf("atr", "xfd", "dcm")

    override fun files(fileName: String, bytes: ByteArray): List<DiskFile>? {
        val disk = AtariDiskImage.of(fileName, bytes) ?: return null
        val entries = AtariDos.entries(disk) ?: return null
        val dos = AtariDosStart.of(disk)
        return entries.map { entry ->
            DiskFile(entry.name, when (AtariProgramStart.of(disk, dos, entry)) {
                is AtariProgramStart.ThroughDos -> PROGRAM
                is AtariProgramStart.WithoutDos -> PROGRAM_WITHOUT_DOS
                null -> null
            })
        }
    }

    /**
     * Each program but DOS's own and the one DOS runs once booted, named
     * without its extension in title case ("STARBLZR.COM" → "Starblzr"),
     * once per title.
     */
    override fun suggestions(files: List<DiskFile>): List<ProgramSuggestion> =
        files.filter { it.startType != null && it.name !in DOS_FILES }
            .map { ProgramSuggestion(clean(it.name), it.name) }
            .distinctBy { it.title.lowercase() }

    override fun canStart(type: FileType) = type == PROGRAM || type == PROGRAM_WITHOUT_DOS

    override fun typeLabel(type: FileType) = if (canStart(type)) "Machine code" else type.token

    override fun startNote(type: FileType): String? =
        if (type == PROGRAM_WITHOUT_DOS) "Runs without DOS, so it may stop if it loads more from the disk" else null

    override fun start(file: StartFile, program: String) = AtariStart(file.file, program)

    private fun clean(name: String): String =
        name.substringBefore('.').split('_').filter { it.isNotEmpty() }
            .joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }

    /**
     * DOS itself, its menu, and AUTORUN.SYS, which DOS runs once booted (a
     * game's own start, or a compilation's menu): BOOT starts them, not
     * START A PROGRAM.
     */
    private val DOS_FILES = setOf("DOS.SYS", "DUP.SYS", "AUTORUN.SYS")
    /** "FILENAME.EXT". */
    private const val NAME_AND_EXTENSION = 12
    /** The largest image read: 65535 double-density sectors, as an `.atr`'s header can count. */
    private const val MAX_DISK_BYTES = 16 + 3 * AtariDiskImage.SINGLE + (65535 - 3) * AtariDiskImage.DOUBLE
}
