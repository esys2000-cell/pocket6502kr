package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.KeyboardNow
import com.rainbowdev.pocket.input.PasteText
import com.rainbowdev.pocket.libretro.CoreMemory
import com.rainbowdev.pocket.roms.RomSpec
import org.junit.Assume.assumeTrue
import java.io.File

/**
 * The user's C64 ROMs (roms/c64, never in the repository), for the tests that
 * read what's in them or start the machine. Without them a test is skipped,
 * saying so.
 */
internal object TestRoms {
    /** Set by the family's build file for every test task. */
    private const val PROPERTY = "pocket.c64.roms"

    val folder = File(System.getProperty(PROPERTY).orEmpty())

    /** [spec]'s bytes, or the test is skipped. */
    fun bytes(spec: RomSpec): ByteArray {
        val file = folder.resolve(spec.canonicalName)
        assumeTrue("no ${spec.canonicalName} in $folder (roms/c64)", file.isFile)
        return file.readBytes()
    }

    val kernal: KernalKeyTables get() = KernalKeyTables.read(bytes(C64Roms.KERNAL))
    val characters: C64CharacterRom get() = C64CharacterRom.read(bytes(C64Roms.CHARACTERS))

    /** The keyboard a start makes from the ROMs. */
    val keyboard: C64RomKeyboard get() = C64RomKeyboard.of(bytes(C64Roms.KERNAL), bytes(C64Roms.CHARACTERS))

    /** [keyboard] as the C64 shows it in [set], read as the engine reads it: from the VIC-II's registers. */
    fun keyboardIn(set: C64CharacterSet): KeyboardNow = checkNotNull(keyboard.now(VicShowing(set)))

    /** [text] as a paste in [set] types it ('\n' is RETURN), the switch off. */
    fun typed(text: String, set: C64CharacterSet = C64CharacterSet.UPPER_GRAPHICS): ByteArray =
        PasteText.prepare(text, switchOn = false, keyboardIn(set).paste).keys

    /** The VIC-II showing BASIC's text screen in [set], as the core's memory has it. */
    private class VicShowing(set: C64CharacterSet) : CoreMemory {
        private val io = ByteArray(0x10000).apply {
            this[0xD011] = 0x1B
            this[0xD016] = 0xC8.toByte()
            this[0xD018] = (0x10 or (set.vicAddress shr 10)).toByte()
            this[0xDD00] = 0x97.toByte()
            this[0xDD02] = 0x3F
        }

        override fun read(space: String, address: Long, size: Int): ByteArray? =
            if (space == "IO") io.copyOfRange(address.toInt(), address.toInt() + size) else null
    }
}
