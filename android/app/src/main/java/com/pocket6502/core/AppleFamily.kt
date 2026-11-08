package com.pocket6502.core

import android.content.Context
import java.io.File

/** The Apple II family (II, II Plus, IIe, IIe Enhanced, IIgs) as a [MachineFamily]. */
object AppleFamily {
    fun create(context: Context): MachineFamily {
        // The IIgs's own files (config.kegs with battery RAM, kegs.log).
        // Only a path: libkegs.so isn't loaded until the IIgs first starts.
        KegsBridge.dataDirectory = File(context.filesDir, "kegs").absolutePath
        return MachineFamily(
            id = "apple",
            models = AppleModel.CATALOG,
            slots = AppleSlots.ALL,
            createEngine = AppleEngines::switch,
            roms = AppleRoms.catalog,
            saves = AppleSaves.codec,
            games = AppleLibrary.rules,
            programs = AppleLibrary.programs,
            librarySnapshots = AppleLibrary.snapshots
        )
    }
}
