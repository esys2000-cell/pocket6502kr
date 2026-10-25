package com.pocket6502.core

/**
 * START A TITLE (DISK_BROWSER_DESIGN.md, "START A TITLE DIRECTLY"): boot a
 * DOS 3.3 disk and start one of its files instead of the disk's greeting
 * program (its menu). The bridge (autostart.cpp) swaps the name in memory;
 * the disk itself is never changed.
 */
object AutoStart {

    /** One file to start: [file] exactly as in the DOS 3.3 catalog, [type] its type letter (A, I, B, T). */
    data class Target(val file: String, val type: Char, val title: String) {
        val command: Int get() = commandFor(type)
    }

    /** DOS's command byte for a file type: RUN for BASIC, BRUN for machine code, EXEC for text; 0 if none. */
    fun commandFor(type: Char): Int = when (type) {
        'A', 'I' -> 0x06
        'B' -> 0x34
        'T' -> 0x14
        else -> 0
    }

    /** The types that can be started. */
    fun canStart(type: Char?): Boolean = type != null && commandFor(type) != 0

    /** How a type is shown on START A TITLE…'s rows. */
    fun typeLabel(type: Char): String = when (type) {
        'A' -> "Applesoft"
        'I' -> "Integer BASIC"
        'B' -> "machine code"
        'T' -> "text (EXEC)"
        else -> type.toString()
    }

    /** DOS keeps at most this many characters of a name. */
    const val MAX_NAME = 30

    /** What the bridge reports (autostart::Result): logged, not shown. */
    enum class Result(val code: Int) {
        NONE(0), WAITING(1), STARTED(2), GAVE_UP(3), NOT_USED(4), CANCELLED(5);

        companion object {
            fun of(code: Int): Result = entries.firstOrNull { it.code == code } ?: NONE
        }
    }
}
