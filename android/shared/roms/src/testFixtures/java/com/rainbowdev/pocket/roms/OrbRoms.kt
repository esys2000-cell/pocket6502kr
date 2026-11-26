package com.rainbowdev.pocket.roms

import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbRom
import com.rainbowdev.pocket.core.OrbSlots

/**
 * The Orb's ROMs (core's [OrbModel]): each Mark's own, built in; a
 * character ROM two Marks share; the Marks' drive firmware, one of it the
 * hard disk's; and the Grand's two ([OrbRom]), read from the ROM folder,
 * as a choice. Core's [com.rainbowdev.pocket.core.FakeBootRoms] says the
 * same in core's terms; [FakeBootRomsTest] holds them to it.
 */
object OrbRoms {
    private val marks: Set<MachineModel> = OrbModel.entries.filterTo(HashSet()) { it.group == OrbModel.MARK_GROUP }

    private fun hash(n: Int) = n.toString().padStart(64, '0')

    val catalog = RomCatalog(listOf(
        RomSpec("Mark1.rom", RomMatch.image(12_288, hash(1)), setOf(OrbModel.MARK_I), "MARK I", RomKind.MACHINE, bundled = true),
        RomSpec("Mark2.rom", RomMatch.image(12_288, hash(2)), setOf(OrbModel.MARK_II), "MARK II", RomKind.MACHINE, bundled = true),
        RomSpec("Mark3.rom", RomMatch.image(16_384, hash(3)), setOf(OrbModel.MARK_III), "MARK III", RomKind.MACHINE, bundled = true),
        RomSpec("Mark3_Plus.rom", RomMatch.image(16_384, hash(4)), setOf(OrbModel.MARK_III_PLUS), "MARK III PLUS", RomKind.MACHINE, bundled = true),
        RomSpec("Mark_Video.rom", RomMatch.image(2_048, hash(5)), setOf(OrbModel.MARK_I, OrbModel.MARK_II), "MARK I / MARK II",
            RomKind.CHARACTER, bundled = true
        ),
        RomSpec("Floppy.rom", RomMatch.image(256, hash(6)), marks, "MARKS · FLOPPY", RomKind.FIRMWARE, bundled = true),
        RomSpec("HardDisk.bin", RomMatch.image(256, hash(7)), marks, "MARKS · HARD DISK", RomKind.FIRMWARE, forSlot = OrbSlots.HD.id, bundled = true),
        RomSpec(OrbRom.ROM_B.file, RomMatch.image(262_144, hash(8)), setOf(OrbModel.GRAND), "GRAND · ROM B", RomKind.MACHINE, choice = OrbRom.ROM_B),
        RomSpec(OrbRom.ROM_A.file, RomMatch.image(131_072, hash(9)), setOf(OrbModel.GRAND), "GRAND · ROM A", RomKind.MACHINE, choice = OrbRom.ROM_A)
    ))
}
