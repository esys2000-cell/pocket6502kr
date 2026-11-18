package com.rainbowdev.pocket.family

import com.rainbowdev.pocket.core.Engine
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.PowerOnFronts
import com.rainbowdev.pocket.core.requireOneBootSlotPerFormat
import com.rainbowdev.pocket.roms.RomCatalog

/** The machines a family runs: its models, their drives and ROMs, their keys before a start, and the engine that runs them. */
class FamilyMachines(
    val models: ModelCatalog,
    /** Every media slot any of its models has, as the drives keep them; no two booting ones take the same format. */
    val slots: List<MediaSlot>,
    val roms: RomCatalog,
    /** The first guess at a frame's size, before a machine runs. */
    val startFrame: FrameSize,
    /** A new engine for a screen: one that runs whichever model is started. */
    val createEngine: () -> Engine,
    /** What its keys show while nothing runs, from its ROMs ([com.rainbowdev.pocket.core.PowerOnKeys]); nothing by default. */
    val powerOnFronts: PowerOnFronts = PowerOnFronts.NONE
) {
    init {
        requireOneBootSlotPerFormat(slots)
    }
}
