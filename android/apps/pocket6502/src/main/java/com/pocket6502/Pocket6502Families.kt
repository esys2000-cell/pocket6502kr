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
     * [processes]: its one [EngineProcesses]; [android]: the phone's
     * Android version (Build.VERSION.SDK_INT), as the Amiga needs Android 9
     * ([AmigaFamily.MINIMUM_ANDROID]) and isn't offered before.
     */
    fun create(filesDir: File, processes: EngineProcesses, android: Int): List<MachineFamily> =
        listOfNotNull(
            AppleFamily.create(filesDir),
            CommodoreFamily.create(filesDir, processes),
            AtariFamily.create(filesDir, processes),
            AmigaFamily.create(filesDir, processes).takeIf { android >= AmigaFamily.MINIMUM_ANDROID }
        )
}
