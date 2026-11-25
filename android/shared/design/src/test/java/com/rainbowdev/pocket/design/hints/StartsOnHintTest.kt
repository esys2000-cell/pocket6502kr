package com.rainbowdev.pocket.design.hints

import com.rainbowdev.pocket.core.FAKE_TERMS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The hint on a game page's MODEL/ROM line: what BOOT starts the game on. */
class StartsOnHintTest {
    private val page = HintSignals(front = HintLayer.LIBRARY)

    /** The hint due with [targets] on screen, every hint but [unseen] already seen. */
    private fun next(catalog: List<HintSpec>, targets: Set<HintTarget>, signals: HintSignals, unseen: Set<HintId>): HintId? {
        val others = catalog.map { it.id.key }.toSet() - unseen.map { it.key }.toSet()
        return HintRules.next(signals, targets, others, catalog)?.id
    }

    @Test
    fun theLineSaysWhatBootStartsTheGameOnWhereverItShows() {
        assertEquals("every game's line has it, a MODEL alone as much as a ROM",
            HintId.PAGE_STARTS_ON,
            next(FakeHints.SHARED, setOf(HintTarget.PAGE_STARTS_ON), page, setOf(HintId.PAGE_STARTS_ON)))
        assertNull("not over a popup on the page",
            next(FakeHints.SHARED, setOf(HintTarget.PAGE_STARTS_ON), HintSignals(front = HintLayer.DIALOG), setOf(HintId.PAGE_STARTS_ON)))
    }

    /** A game that could be another machine's: the box says so first, and only on such a game. */
    @Test
    fun theMachineHintComesBeforeTheLinesOwnOnlyWhereTagged() {
        val couldDiffer = setOf(HintTarget.PAGE_STARTS_ON, HintTarget.PAGE_MACHINE_CHOICE)
        assertEquals(HintId.PAGE_MACHINE_CHOICE,
            next(FakeHints.SHARED, couldDiffer, page, setOf(HintId.PAGE_STARTS_ON, HintId.PAGE_MACHINE_CHOICE)))
        assertEquals("a game that's surely one machine's isn't tagged for it", HintId.PAGE_STARTS_ON,
            next(FakeHints.SHARED, setOf(HintTarget.PAGE_STARTS_ON), page, setOf(HintId.PAGE_STARTS_ON, HintId.PAGE_MACHINE_CHOICE)))
    }

    @Test
    fun aFamilysRomHintOnTheLineComesAfterTheLinesOwn() {
        val romHint = HintSpec(id = HintId("orb_rom"), target = HintTarget.PAGE_ROM_CHOICE, title = "ROM", text = "Turn ROM.")
        val family = FamilyHints(FakeHints.FAMILY.written, listOf(PlacedHint(before = HintId.PAGE_NO_PICTURE, romHint)), seenTag = null)
        val catalog = HintCatalog.shared(FAKE_TERMS, family, FakeHints.ORB_INPUTS)
        val line = setOf(HintTarget.PAGE_STARTS_ON, HintTarget.PAGE_ROM_CHOICE)

        assertEquals("what the line is, before what to choose on it",
            HintId.PAGE_STARTS_ON, next(catalog, line, page, setOf(HintId.PAGE_STARTS_ON, romHint.id)))
        assertNull("a line with no ROM drum isn't tagged for the ROM hint",
            next(catalog, setOf(HintTarget.PAGE_STARTS_ON), page, setOf(romHint.id)))
    }
}
