package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.ControlPortHardware

/**
 * The machine atari800 builds, whichever TV it was made for ([AtariTv]):
 * the same chips, OS and ports on either TV but for the video chip's
 * standard.
 */
enum class AtariCoreModel(
    /** As SYS → MODEL and catalogs name it: "800XL". */
    val label: String,
    /** "Atari 800XL". */
    val fullName: String,
    /** As the core's `atari800_system` names it. */
    val system: String,
    /** Its controller ports: two on the XL and XE, four on the 400/800. */
    val ports: ControlPortHardware
) {
    XL_800("800XL", "Atari 800XL", "800XL (64K)", AtariPorts.XL),
    XE_130("130XE", "Atari 130XE", "130XE (128K)", AtariPorts.XL),
    ORIGINAL_800("400/800", "Atari 400/800", "400/800 (OS B)", AtariPorts.ORIGINAL)
}
