package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.FamilyStart

/**
 * A file's type as its family names it (DOS 3.3's "B", a C64's "PRG"):
 * shown through [ProgramReader.typeLabel], and kept whole in the library.
 */
@JvmInline
value class FileType(val token: String)

/**
 * One file on a disk, as PROGRAMS lists it: [name] as the disk's
 * directory has it (subdirectories as "DIR/FILE"); [startType] its type
 * when START A PROGRAM can start it ([ProgramReader.canStart]), else null.
 */
data class DiskFile(val name: String, val startType: FileType?)

/** A program PROGRAMS offers: [title] ("Star Blazer"), from the disk's [file] ("STAR.BLAZER"). */
data class ProgramSuggestion(val title: String, val file: String)

/**
 * One disk system's way into its disks' programs (SHARED_MODULES_DESIGN.md
 * 4.8): the PROGRAMS screen's suggestions, and the files START A PROGRAM
 * starts. Its [FileType]s are its own; a family has one per disk system
 * ([ProgramReaders]), each reading the disks with its [extensions].
 */
interface ProgramReader {
    /** The largest disk image [files] is given, in bytes. */
    val maxBytes: Int

    /** The longest file name a saved start can have. */
    val maxNameLength: Int

    /** The disk formats [files] reads, as the user knows them ("DOS 3.3 / ProDOS"). */
    val formats: String

    /** The disk images [files] reads, by extension (lower case): no other reader of the family's reads them. */
    val extensions: Set<String>

    /** The files on the disk [fileName], from its [bytes], in directory order; null when it can't be read. */
    fun files(fileName: String, bytes: ByteArray): List<DiskFile>?

    /**
     * Of [files] (as [files] lists them), the ones worth offering as programs,
     * cleaned ("STAR.BLAZER" → "Star Blazer"), each with its file.
     */
    fun suggestions(files: List<DiskFile>): List<ProgramSuggestion>

    /** START A PROGRAM can start a file of [type]: [files] gives a [DiskFile.startType] for these only. */
    fun canStart(type: FileType): Boolean

    /** How [type] is shown on START A PROGRAM's rows ("Applesoft BASIC"). */
    fun typeLabel(type: FileType): String

    /** Why a program of [type] may not start this way, for START A PROGRAM; null when it does. */
    fun startNote(type: FileType): String?

    /**
     * What starting one of its programs directly means on these disks, under
     * START A PROGRAM's list ([SKIPS_THE_MENU] for a disk whose own menu or
     * boot program is passed by); null when there's nothing to say (a
     * WHDLoad game starts each program as BOOT would).
     */
    val directStartNote: String?

    /** The start that runs [file] as [program] ([FamilyStart.title]). */
    fun start(file: StartFile, program: String): FamilyStart

    companion object {
        /** A disk system whose programs START A PROGRAM loads past the disk's own menu or boot program. */
        const val SKIPS_THE_MENU =
            "This skips the disk's menu. A program that needs the menu to set things up first may not run, so use BOOT for it."
    }

    /**
     * Whether BOOT can start the disk whose [files] these are as it is
     * (null, as every disk so far), or must be told which of its programs to
     * start: those it chooses from, named as [suggestions] names them, each
     * a file [canStart] starts. A WHDLoad game with several and no main one
     * is the first.
     */
    fun bootChoices(files: List<DiskFile>): List<ProgramSuggestion>? = null
}
