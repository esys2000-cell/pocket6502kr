package com.rainbowdev.pocket.design.hints

import com.rainbowdev.pocket.core.FAKE_TERMS
import com.rainbowdev.pocket.core.GRAND_TERMS
import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

/** Each machine's hints, in its model's terms ([HintCatalogs]). */
class HintCatalogsTest {
    private val catalogs = HintCatalogs(OrbModel.CATALOG, FakeHints.FAMILY, features = emptyList())

    private fun HintCatalogs.text(model: OrbModel, id: HintId) = of(model).single { it.id == id }.text

    @Test
    fun eachModelsHintsNameItInItsTerms() {
        assertEquals(
            "With the keyboard hidden, VIEW → VIEWPORT lets you pinch the Orb's screen to any size.",
            catalogs.text(OrbModel.MARK_II, HintId.FULL_KEYS_HIDDEN)
        )
        assertEquals(
            "With the keyboard hidden, VIEW → VIEWPORT lets you pinch the Grand's screen to any size.",
            catalogs.text(OrbModel.GRAND, HintId.FULL_KEYS_HIDDEN)
        )
    }

    /** A hint seen is kept by its key, so a model switch mustn't change which hints there are. */
    @Test
    fun everyModelHasTheSameHintsInTheSameOrder() {
        val ids = catalogs.of(OrbModel.MARK_I).map { it.id }
        OrbModel.entries.forEach { assertEquals(ids, catalogs.of(it).map { spec -> spec.id }) }
    }

    @Test
    fun modelsNamedAlikeShareOneCatalogue() {
        assertEquals(setOf(FAKE_TERMS, GRAND_TERMS), OrbModel.entries.map { it.terms }.toSet())
        assertEquals(2, catalogs.all.size)
        assertSame(catalogs.of(OrbModel.MARK_I), catalogs.of(OrbModel.MARK_III_PLUS))
    }

    @Test
    fun aFamilyWhoseHintsDontFitIsRefusedWhenTheAppStarts() {
        val lost = PlacedHint(HintId("no_such_hint"), HintSpec(HintId("lost"), HintTarget.VIEWPORT, title = "lost", text = "lost"))
        assertThrows(IllegalArgumentException::class.java) {
            HintCatalogs(OrbModel.CATALOG, FamilyHints(FakeHints.FAMILY.written, listOf(lost)), features = emptyList())
        }
    }
}
