package com.pocket6502.hints

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** A family's and a feature's hints, placed among the shared ones ([HintCatalog.with]). */
class HintCatalogTest {
    private fun placed(key: String, before: HintId) =
        PlacedHint(before, HintSpec(HintId(key), HintTarget.VIEWPORT, title = key, text = key))

    @Test
    fun withNothingAddedItIsTheSharedCatalogue() {
        assertEquals(HintCatalog.SHARED, HintCatalog.with(emptyList()))
    }

    @Test
    fun eachGoesJustBeforeItsHintInTheOrderGiven() {
        val ids = HintCatalog.with(
            listOf(placed("first", HintId.SAVE_REMINDER), placed("second", HintId.SAVE_REMINDER), placed("other", HintId.ROM_HELP))
        ).map { it.id }
        val reminder = ids.indexOf(HintId.SAVE_REMINDER)
        assertEquals(listOf(HintId("first"), HintId("second")), ids.subList(reminder - 2, reminder))
        assertEquals(HintId("other"), ids[ids.indexOf(HintId.ROM_HELP) - 1])
        assertEquals(HintCatalog.SHARED.map { it.id }, ids - setOf(HintId("first"), HintId("second"), HintId("other")))
    }

    @Test
    fun aHintPlacedBeforeOneTheCatalogueHasNotIsRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            HintCatalog.with(listOf(placed("lost", HintId("no_such_hint"))))
        }
    }
}
