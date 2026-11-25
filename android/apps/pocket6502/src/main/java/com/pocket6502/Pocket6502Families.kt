package com.pocket6502

import com.pocket6502.apple.AppleFamily
import com.rainbowdev.pocket.amiga.AmigaFamily
import com.rainbowdev.pocket.atari.AtariFamily
import com.rainbowdev.pocket.commodore.CommodoreFamily
import com.rainbowdev.pocket.libretro.EngineProcesses
import com.rainbowdev.pocket.family.MachineFamily
import java.io.File

/** Pocket6502's machine families, given to [com.rainbowdev.pocket.ui.AppMachines]. */
object Pocket6502Families {
    /**
     * The Apple first: its default model, video mode, settings and profile
     * format are the app's. [filesDir]: the app's own files folder;
     * [processes]: its one [EngineProcesses].
     */
    fun create(filesDir: File, processes: EngineProcesses): List<MachineFamily> =
        listOf(
            AppleFamily.create(filesDir),
            CommodoreFamily.create(filesDir, processes),
            AtariFamily.create(filesDir, processes),
            AmigaFamily.create(filesDir, processes)
        )
}
