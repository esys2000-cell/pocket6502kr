package com.rainbowdev.pocket.design.hints

import com.rainbowdev.pocket.core.FAKE_TERMS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * The shared hints in a family's words ([HintCatalog.shared]), and a
 * family's and a feature's hints placed among them ([HintCatalog.with]).
 */
class HintCatalogTest {
    private val family = FakeHintTexts.TEXTS

    private fun placed(key: String, before: HintId) =
        PlacedHint(before, HintSpec(HintId(key), HintTarget.VIEWPORT, title = key, text = key))

    @Test
    fun eachHintTheFamilyWritesSaysWhatTheFamilyWrote() {
        val shown = FakeHintTexts.SHARED.associate { it.id to it.text }
        HintCatalog.FAMILY_WRITTEN.forEach { assertEquals(family.written.getValue(it), shown[it]) }
    }

    @Test
    fun theOtherHintsNameTheMachineInTheFamilysTerms() {
        val viewport = FakeHintTexts.SHARED.single { it.id == HintId.FULL_KEYS_HIDDEN }
        assertEquals("RESIZE THE ORB'S SCREEN", viewport.title)
        assertEquals("With the keyboard hidden, VIEW → VIEWPORT lets you pinch the Orb's screen to any size.", viewport.text)
    }

    @Test
    fun aFamilyThatLeavesOutAHintsTextIsRefused() {
        val short = FamilyHintTexts(FAKE_TERMS, family.written - HintId.ROM_HELP)
        assertThrows(IllegalArgumentException::class.java) { HintCatalog.shared(short) }
    }

    @Test
    fun aFamilyThatWritesAHintTheCatalogueWritesItselfIsRefused() {
        val extra = FamilyHintTexts(FAKE_TERMS, family.written + (HintId.SAVE_REMINDER to "Save!"))
        assertThrows(IllegalArgumentException::class.java) { HintCatalog.shared(extra) }
    }

    @Test
    fun withNothingAddedItIsTheSharedCatalogue() {
        assertEquals(FakeHintTexts.SHARED.map { it.id }, HintCatalog.with(family, emptyList()).map { it.id })
    }

    @Test
    fun eachGoesJustBeforeItsHintInTheOrderGiven() {
        val ids = HintCatalog.with(
            family,
            listOf(placed("first", HintId.SAVE_REMINDER), placed("second", HintId.SAVE_REMINDER), placed("other", HintId.ROM_HELP))
        ).map { it.id }
        val reminder = ids.indexOf(HintId.SAVE_REMINDER)
        assertEquals(listOf(HintId("first"), HintId("second")), ids.subList(reminder - 2, reminder))
        assertEquals(HintId("other"), ids[ids.indexOf(HintId.ROM_HELP) - 1])
        assertEquals(FakeHintTexts.SHARED.map { it.id }, ids - setOf(HintId("first"), HintId("second"), HintId("other")))
    }

    @Test
    fun aHintPlacedBeforeOneTheCatalogueHasNotIsRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            HintCatalog.with(family, listOf(placed("lost", HintId("no_such_hint"))))
        }
    }
}
