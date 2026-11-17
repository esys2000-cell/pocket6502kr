package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.RomChoice


/**
 * The Apple IIgs ROMs KEGS runs (IIGS_DESIGN.md section 7), newest first.
 * Either one is enough for the IIgs ([AppleRoms]); a game can need one in
 * particular (old cracks check for ROM 01), so a game card can choose it.
 */
enum class IigsRom(override val label: String) : RomChoice {
    ROM_03("03"),
    ROM_01("01");

    override val group: String get() = GROUP
    override val title: String get() = "IIgs ROM $label"

    companion object {
        private const val GROUP = "iigs"
    }
}
