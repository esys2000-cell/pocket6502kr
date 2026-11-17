package com.pocket6502.check

import java.io.File

/**
 * `10 PRINT"POCKET6502 CHECK"` as a C64 `.prg`. In the program slot it runs
 * as the C64 starts and ends at READY., so a save state has something in a
 * slot (a save needs one), with nothing from the user's library.
 */
object C64CheckProgram {
    const val FILE_NAME = "pocket6502-check.prg"

    /** What it prints, on a line of its own. */
    const val SHOWN = "POCKET6502 CHECK"

    /** Where BASIC programs start in the C64's memory. */
    private const val LOAD_ADDRESS = 0x0801
    private const val PRINT_TOKEN = 0x99
    private const val LINE_NUMBER = 10

    fun write(file: File): File {
        val body = byteArrayOf(PRINT_TOKEN.toByte()) + "\"$SHOWN\"".toByteArray(Charsets.US_ASCII) + 0
        // The line's link to the next, its number, its text; then a link of 0: the program's end.
        val next = LOAD_ADDRESS + 2 + 2 + body.size
        file.writeBytes(word(LOAD_ADDRESS) + word(next) + word(LINE_NUMBER) + body + word(0))
        return file
    }

    private fun word(value: Int) = byteArrayOf((value and 0xFF).toByte(), (value shr 8).toByte())
}
