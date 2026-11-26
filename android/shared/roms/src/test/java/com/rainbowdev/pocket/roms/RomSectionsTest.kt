package com.rainbowdev.pocket.roms

import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RomSectionsTest {
    private val statuses = OrbRoms.catalog.specs.map { RomStatus(it, RomValidationState.MISSING) }

    /** Each section as "SYSTEM: KIND [names], KIND [names]". */
    private fun shown(sections: List<RomSection>) = sections.map { section ->
        section.group.title + ": " + section.kinds.joinToString { kind ->
            kind.kind.name + " " + kind.statuses.map { it.spec.canonicalName }
        }
    }

    @Test
    fun romsAreListedSystemBySystemThenKindByKind() {
        assertEquals(
            listOf(
                "ORB MARK: MACHINE [Mark1.rom, Mark2.rom, Mark3.rom, Mark3_Plus.rom], CHARACTER [Mark_Video.rom], " +
                    "FIRMWARE [Floppy.rom, HardDisk.bin]",
                "ORB GRAND: MACHINE [Grand_B.rom, Grand_A.rom]"
            ),
            shown(romSections(listOf(OrbModel.MARK_GROUP, OrbModel.GRAND_GROUP), statuses))
        )
    }

    @Test
    fun systemsComeInTheGivenOrder() {
        assertEquals(
            listOf("ORB GRAND", "ORB MARK"),
            romSections(listOf(OrbModel.GRAND_GROUP, OrbModel.MARK_GROUP), statuses).map { it.group.title }
        )
    }

    @Test
    fun aSystemWithNoRomsHasNoSection() {
        val marks = statuses.filter { it.spec.group == OrbModel.MARK_GROUP }
        assertEquals(listOf("ORB MARK"), romSections(listOf(OrbModel.MARK_GROUP, OrbModel.GRAND_GROUP), marks).map { it.group.title })
    }

    @Test
    fun aRomOfASystemNotListedIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { romSections(listOf(OrbModel.MARK_GROUP), statuses) }
    }

    @Test
    fun aRomIsForTheModelsOfOneSystem() {
        assertThrows(IllegalArgumentException::class.java) {
            RomSpec("Both.rom", RomMatch.image(1, ""), setOf(OrbModel.MARK_III, OrbModel.GRAND), "BOTH", RomKind.MACHINE)
        }
        assertThrows(IllegalArgumentException::class.java) {
            RomSpec("None.rom", RomMatch.image(1, ""), emptySet(), "NONE", RomKind.MACHINE)
        }
    }

    @Test
    fun theListIsEachSystemsHeadingModelsThenEachKindsHeadingAndRows() {
        val grand = OrbModel.GRAND_GROUP
        val items = romListItems(romSections(listOf(grand), statuses.filter { it.spec.group == grand }))
        assertEquals(
            listOf(grand.id, "${grand.id}/models", "${grand.id}/MACHINE", "Grand_B.rom", "Grand_A.rom"),
            items.map { it.key }
        )
        assertEquals("a ROM's row, where the list scrolls to it", 3, items.firstRowOf(setOf("Grand_B.rom", "Grand_A.rom")))
        assertEquals(null, items.firstRowOf(setOf("Mark1.rom")))
    }
}

