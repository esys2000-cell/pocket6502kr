package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.KeyFronts
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.PowerOnFronts
import java.io.File
import java.io.IOException

/**
 * The C64's keys as it switches on, from the KERNAL and character ROM its
 * next start reads ([C64RomKeyboard.read], as [C64Machine] reads them): the
 * same fronts the running C64 shows until a program changes its character set.
 * Every model starts from the same two ROMs.
 */
internal object C64PowerOnFronts : PowerOnFronts {
    override fun read(model: MachineModel, romDirectory: String?): KeyFronts {
        val roms = romDirectory?.let(::File) ?: return KeyFronts.NONE
        return try {
            C64RomKeyboard.read(roms).atPowerOn.fronts
        } catch (missing: IOException) {
            KeyFronts.NONE
        } catch (notRoms: IllegalArgumentException) {
            KeyFronts.NONE
        }
    }
}
