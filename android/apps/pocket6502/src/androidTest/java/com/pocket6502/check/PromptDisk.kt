package com.pocket6502.check

import java.io.File

/**
 * A 140 KB 5.25" disk whose boot sector goes straight to BASIC: every Apple
 * that boots from slot 6 (II Plus, IIe, IIgs) ends at the `]` prompt, with
 * nothing from the user's library. The rest of the disk is blank, so it also
 * serves as a disk to insert, protect and eject.
 */
object PromptDisk {
    const val SIZE = 35 * 16 * 256

    /** Its name in the app (drive pill, save states), to find its save among the user's. */
    const val FILE_STEM = "pocket6502-check"
    const val FILE_NAME = "$FILE_STEM.dsk"

    /** BASIC's prompt, alone on its line. */
    const val PROMPT = "]"

    /**
     * Track 0 sector 0, loaded at $800 by the disk card's ROM, which jumps to $801:
     * one sector; JSR INIT ($FB2F, text mode); JSR HOME ($FC58); JMP $E000 (Applesoft).
     */
    private val BOOT_SECTOR = byteArrayOf(
        0x01,
        0x20, 0x2F, 0xFB.toByte(),
        0x20, 0x58, 0xFC.toByte(),
        0x4C, 0x00, 0xE0.toByte()
    )

    fun write(file: File): File {
        val image = ByteArray(SIZE)
        BOOT_SECTOR.copyInto(image)
        file.writeBytes(image)
        return file
    }

    /** The screen shows the prompt on a line of its own. */
    fun atPrompt(screen: String) = screen.lines().any { it.trim() == PROMPT }
}
