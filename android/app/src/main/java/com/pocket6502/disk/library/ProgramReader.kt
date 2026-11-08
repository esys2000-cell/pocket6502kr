package com.pocket6502.disk.library

import com.pocket6502.core.FamilyStart

/**
 * One file on a disk, as PROGRAMS ON DISK lists it: [name] as the disk's
 * directory has it (subdirectories as "DIR/FILE"); [startType] its type
 * when START A PROGRAM can start it ([ProgramReader.typeLabel]), else null.
 */
data class DiskFile(val name: String, val startType: Char?)

/**
 * A family's way into its disks' programs (SHARED_MODULES_DESIGN.md 4.8):
 * PROGRAMS ON DISK's suggestions, and the files START A PROGRAM starts.
 */
interface ProgramReader {
    /** The largest disk image [files] is given, in bytes. */
    val maxBytes: Int

    /** The longest file name a saved start can have. */
    val maxNameLength: Int

    /** True for the disks [files] can read, by name. */
    fun canRead(fileName: String): Boolean

    /** The files on the disk [fileName], from its [bytes], in directory order; null when it can't be read. */
    fun files(fileName: String, bytes: ByteArray): List<DiskFile>?

    /**
     * Of [names] (as [files] lists them), the ones worth offering as programs,
     * cleaned ("STAR.BLAZER" → "Star Blazer"), each with its file:
     * (program, file name).
     */
    fun suggestions(names: List<String>): List<Pair<String, String>>

    /** START A PROGRAM can start a file of [type]. */
    fun canStart(type: Char): Boolean

    /** How [type] is shown on START A PROGRAM's rows ("Applesoft BASIC"). */
    fun typeLabel(type: Char): String

    /** Why a program of [type] may not start this way, for START A PROGRAM; null when it does. */
    fun startNote(type: Char): String?

    /** The start that runs [file] as [program] ([FamilyStart.title]). */
    fun start(file: StartFile, program: String): FamilyStart
}
