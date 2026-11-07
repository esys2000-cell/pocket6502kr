package com.pocket6502.core

import com.pocket6502.disk.library.DiskDirectory
import java.io.File

/**
 * START A PROGRAM (DISK_BROWSER_DESIGN.md, "START A TITLE DIRECTLY"): boot a
 * DOS 3.3 disk and start one of its files instead of the disk's greeting
 * program (its menu). The bridge (autostart.cpp) swaps the name in memory,
 * or, for a binary file on a loader disk, loads it without DOS
 * ([withoutDos]); the disk itself is never changed.
 */
object AutoStart {

    /** One file to start: [file] exactly as in the DOS 3.3 catalog, [type] its type letter (A, I, B, T). */
    data class Target(val file: String, val type: Char, override val title: String) : FamilyStart {
        val command: Int get() = commandFor(type)
    }

    /** START A PROGRAM's target in [start]: the only [FamilyStart] the Apple's screens build. */
    fun targetOf(start: EngineStart): Target? = when (val family = start.familyStart) {
        null -> null
        is Target -> family
        else -> throw IllegalArgumentException("Not an Apple start: $family")
    }

    /** DOS's command byte for a file type: RUN for BASIC, BRUN for binary, EXEC for text; 0 if none. */
    fun commandFor(type: Char): Int = when (type) {
        'A', 'I' -> 0x06
        'B' -> 0x34
        'T' -> 0x14
        else -> 0
    }

    /** The types that can be started. */
    fun canStart(type: Char?): Boolean = type != null && commandFor(type) != 0

    /** How a type is shown on START A PROGRAM's rows: the names Apple II users know from CATALOG. */
    fun typeLabel(type: Char): String = when (type) {
        'A' -> "Applesoft BASIC"
        'I' -> "Integer BASIC"
        'B' -> "Binary"
        'T' -> "Text"
        else -> type.toString()
    }

    /**
     * Integer BASIC isn't built into the II Plus or IIe (START A PROGRAM isn't
     * offered on the original Apple II, the one that has it), and starting a
     * title skips the disk's menu, which is what would load it.
     */
    fun startsDirectly(type: Char): Boolean = type != 'I'

    /** DOS keeps at most this many characters of a name. */
    const val MAX_NAME = 30

    /**
     * START A PROGRAM without DOS (START_WITHOUT_DOS.md): [target]'s file
     * read from [disk] (drive 1's working copy) when it's a binary file on a
     * disk that doesn't boot DOS 3.3's own boot sector (a loader such as
     * Beautiful Boot); null when DOS should start it, as before.
     */
    fun withoutDos(disk: File?, target: Target?): DiskDirectory.BinaryFile? {
        if (disk == null || target == null || target.type != 'B') return null
        if (!disk.isFile || disk.length() > DiskDirectory.MAX_FILE_BYTES) return null
        val bytes = runCatching { disk.readBytes() }.getOrNull() ?: return null
        return DiskDirectory.binaryToStartWithoutDos(disk.name, bytes, target.file)
    }

    /** What the bridge reports (autostart::Result): logged, not shown. */
    enum class Result(val code: Int) {
        NONE(0), WAITING(1), STARTED(2), GAVE_UP(3), NOT_USED(4), CANCELLED(5),
        /** Started without DOS: the file was loaded and jumped to. */
        DIRECT(6);

        companion object {
            fun of(code: Int): Result = entries.firstOrNull { it.code == code } ?: NONE
        }
    }
}
