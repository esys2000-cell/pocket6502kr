package com.rainbowdev.pocket.design.hints

import com.rainbowdev.pocket.core.FAKE_TERMS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shared hints in a machine's terms with its family's texts
 * ([HintCatalog.shared]), and a family's and a feature's hints placed
 * among them ([HintCatalog.with]).
 */
class HintCatalogTest {
    private val family = FakeHints.FAMILY

    private fun placed(key: String, before: HintId) =
        PlacedHint(before, HintSpec(HintId(key), HintTarget.VIEWPORT, title = key, text = key))

    @Test
    fun eachHintTheFamilyWritesSaysWhatTheFamilyWrote() {
        val shown = FakeHints.SHARED.associate { it.id to it.text }
        HintCatalog.FAMILY_WRITTEN.forEach { assertEquals(family.written.getValue(it), shown[it]) }
    }

    @Test
    fun theOtherHintsNameTheMachineInItsTerms() {
        val viewport = FakeHints.SHARED.single { it.id == HintId.FULL_KEYS_HIDDEN }
        assertEquals("RESIZE THE ORB'S SCREEN", viewport.title)
        assertEquals("With the keyboard hidden, VIEW → VIEWPORT lets you pinch the Orb's screen to any size.", viewport.text)
    }

    @Test
    fun aFamilyThatLeavesOutAHintsTextIsRefused() {
        val short = FamilyHints(family.written - HintId.DIALOG_PASTE_LONG_LINE, placed = emptyList(), seenTag = null)
        assertThrows(IllegalArgumentException::class.java) { HintCatalog.shared(FAKE_TERMS, short, FakeHints.ORB_INPUTS) }
    }

    @Test
    fun aFamilyThatWritesAHintTheCatalogueWritesItselfIsRefused() {
        val extra = FamilyHints(family.written + (HintId.SAVE_REMINDER to "Save!"), placed = emptyList(), seenTag = null)
        assertThrows(IllegalArgumentException::class.java) { HintCatalog.shared(FAKE_TERMS, extra, FakeHints.ORB_INPUTS) }
    }

    @Test
    fun aFamilyWithNoMouseWritesNoMouseHintsAndShowsNone() {
        val mouseHints = setOf(HintId.STRIP_TOUCHPAD, HintId.MOUSE_ON_PICTURE)
        assertEquals(HintCatalog.FAMILY_WRITTEN - mouseHints, HintCatalog.writtenBy(emptySet()))
        val noMouse = FamilyHints(family.written - mouseHints, placed = emptyList(), seenTag = null)
        val ids = HintCatalog.shared(FAKE_TERMS, noMouse, emptySet()).map { it.id }
        assertTrue("no hint about a mouse it hasn't got", ids.none { it in mouseHints })
        assertEquals("the rest as a machine with a mouse has them", FakeHints.SHARED.map { it.id } - mouseHints, ids)
        assertThrows("a mouse's text it can't show is refused", IllegalArgumentException::class.java) {
            HintCatalog.shared(FAKE_TERMS, family, emptySet())
        }
    }

    @Test
    fun withNothingAddedItIsTheSharedCatalogue() {
        assertEquals(FakeHints.SHARED.map { it.id }, HintCatalog.with(FAKE_TERMS, family, FakeHints.ORB_INPUTS, emptyList()).map { it.id })
    }

    @Test
    fun eachGoesJustBeforeItsHintInTheOrderGiven() {
        val ids = HintCatalog.with(
            FAKE_TERMS,
            FamilyHints(family.written, listOf(placed("first", HintId.SAVE_REMINDER)), seenTag = null),
            FakeHints.ORB_INPUTS,
            listOf(placed("second", HintId.SAVE_REMINDER), placed("other", HintId.ROM_HELP))
        ).map { it.id }
        val reminder = ids.indexOf(HintId.SAVE_REMINDER)
        assertEquals(listOf(HintId("first"), HintId("second")), ids.subList(reminder - 2, reminder))
        assertEquals(HintId("other"), ids[ids.indexOf(HintId.ROM_HELP) - 1])
        assertEquals(FakeHints.SHARED.map { it.id }, ids - setOf(HintId("first"), HintId("second"), HintId("other")))
    }

    @Test
    fun aHintPlacedBeforeOneTheCatalogueHasNotIsRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            HintCatalog.with(FAKE_TERMS, family, FakeHints.ORB_INPUTS, listOf(placed("lost", HintId("no_such_hint"))))
        }
    }
}
