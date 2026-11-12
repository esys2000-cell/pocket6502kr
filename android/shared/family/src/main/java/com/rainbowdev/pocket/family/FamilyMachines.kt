package com.rainbowdev.pocket.family

import com.rainbowdev.pocket.core.Engine
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.requireOneBootSlotPerFormat
import com.rainbowdev.pocket.roms.RomCatalog

/** The machines a family runs: its models, their drives and ROMs, and the engine that runs them. */
class FamilyMachines(
    val models: ModelCatalog,
    /** Every media slot any of its models has, as the drives keep them; no two booting ones take the same format. */
    val slots: List<MediaSlot>,
    val roms: RomCatalog,
    /** The picture before a machine runs: the splash's size, and the first guess at a frame's. */
    val startFrame: FrameSize,
    /** A new engine for a screen: one that runs whichever model is started. */
    val createEngine: () -> Engine
) {
    init {
        requireOneBootSlotPerFormat(slots)
    }
}
