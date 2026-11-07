package com.pocket6502.core

import com.pocket6502.roms.RomChoice
import com.pocket6502.roms.RomStatus
import com.pocket6502.roms.RomValidationState

/**
 * The Apple IIgs ROMs KEGS runs (IIGS_DESIGN.md section 7), newest first.
 * Either one is enough for the IIgs ([AppleRoms]); a game can need one in
 * particular (old cracks check for ROM 01), so a game card can choose it.
 */
enum class IigsRom(
    override val fileName: String,
    override val label: String
) : RomChoice {
    ROM_03("AppleIIgs_ROM03.rom", "03"),
    ROM_01("AppleIIgs_ROM01.rom", "01");

    override val group: String get() = GROUP
    override val title: String get() = "IIgs ROM $label"

    companion object {
        private const val GROUP = "iigs"

        /**
         * The ROM a IIgs starts on when nothing chose one (AUTO): the newest
         * of [available], or null when there's neither.
         */
        fun auto(available: Set<IigsRom>): IigsRom? = entries.firstOrNull { it in available }

        /** The IIgs ROM in the file [fileName]; null for any other ROM. */
        fun forFile(fileName: String): IigsRom? = entries.firstOrNull { it.fileName == fileName }

        /** The IIgs ROMs that are there and valid in [statuses] (the ROM screen's list). */
        fun availableIn(statuses: List<RomStatus>): Set<IigsRom> =
            statuses.filter { it.state == RomValidationState.VALID }
                .mapNotNullTo(HashSet()) { forFile(it.spec.canonicalName) }

        /** A saved choice ([label]) back; null for none, or one this version doesn't know. */
        fun fromLabel(label: String?): IigsRom? = entries.firstOrNull { it.label == label }
    }
}
