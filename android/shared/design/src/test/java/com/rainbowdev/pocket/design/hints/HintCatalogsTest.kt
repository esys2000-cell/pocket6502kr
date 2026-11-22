package com.rainbowdev.pocket.design.hints

import com.rainbowdev.pocket.core.FAKE_TERMS
import com.rainbowdev.pocket.core.GRAND_TERMS
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

/** Each machine's hints, in its model's terms ([HintCatalogs]). */
class HintCatalogsTest {
    private val catalogs = HintCatalogs(FakeHints.BOTH, features = emptyList())

    private fun HintCatalogs.spec(model: MachineModel, id: HintId) = of(model).single { it.id == id }
    private fun HintCatalogs.text(model: MachineModel, id: HintId) = spec(model, id).text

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
        assertEquals(3, catalogs.all.size)
        assertSame(catalogs.of(OrbModel.MARK_I), catalogs.of(OrbModel.MARK_III_PLUS))
    }

    @Test
    fun aFamilyWhoseHintsDontFitIsRefusedWhenTheAppStarts() {
        val lost = PlacedHint(HintId("no_such_hint"), HintSpec(HintId("lost"), HintTarget.VIEWPORT, title = "lost", text = "lost"))
        assertThrows(IllegalArgumentException::class.java) {
            HintCatalogs(listOf(HintCatalogs.Family(OrbModel.CATALOG, FamilyHints(FakeHints.FAMILY.written, listOf(lost), null))), emptyList())
        }
    }

    @Test
    fun eachFamilysMachinesAreNamedInItsWordsWithItsTexts() {
        assertEquals(
            "With the keyboard hidden, VIEW → VIEWPORT lets you pinch the Kit's screen to any size.",
            catalogs.text(KitModel.ONE, HintId.FULL_KEYS_HIDDEN)
        )
        assertEquals("The Kit's words for dialog_paste_long_line.", catalogs.text(KitModel.ONE, HintId.DIALOG_PASTE_LONG_LINE))
        assertEquals("The Orb's words for dialog_paste_long_line.", catalogs.text(OrbModel.MARK_II, HintId.DIALOG_PASTE_LONG_LINE))
    }

    /**
     * The library, the editor, ROM SETUP and the save states show games,
     * profiles and ROMs of every machine, whichever is current: a hint there
     * reads the same for each (it named the current machine's screen on
     * another machine's game card).
     */
    @Test
    fun aHintOffTheGameScreenNamesNoMachine() {
        val everyMachines = setOf(HintLayer.LIBRARY, HintLayer.EDITOR, HintLayer.ROM_SETUP, HintLayer.SAVE_STATES)
        fun offTheGame(model: MachineModel) = catalogs.of(model).filter { it.target.layer in everyMachines }.associate { it.id to it.text }
        val orb = offTheGame(OrbModel.MARK_II)
        val kit = offTheGame(KitModel.ONE)
        (orb.keys intersect kit.keys).forEach { id -> assertEquals("$id", orb[id], kit[id]) }
    }

    /** Seeing one family's own text of a hint mustn't hide another's; a shared hint is seen once for all. */
    @Test
    fun aFamilysOwnTextsAreSeenApartAndSharedHintsTogether() {
        HintCatalog.FAMILY_WRITTEN.forEach { id ->
            assertEquals(id.key, catalogs.spec(OrbModel.MARK_II, id).seenKey)
            assertEquals("${id.key}.kit", catalogs.spec(KitModel.ONE, id).seenKey)
        }
        val shared = catalogs.of(KitModel.ONE).filter { it.id !in HintCatalog.FAMILY_WRITTEN }
        assertNotEquals(emptyList<HintSpec>(), shared)
        shared.forEach { assertEquals(it.id.key, it.seenKey) }
    }

    @Test
    fun familiesSeenUnderOneKeyAreRefused() {
        val bareKit = HintCatalogs.Family(KitModel.CATALOG, FamilyHints(FakeHints.KIT.written, emptyList(), seenTag = null))
        assertThrows(IllegalArgumentException::class.java) { HintCatalogs(listOf(FakeHints.BOTH[0], bareKit), emptyList()) }
        val twice = HintCatalogs.Family(OrbModel.CATALOG, FakeHints.KIT)
        assertThrows(IllegalArgumentException::class.java) { HintCatalogs(FakeHints.BOTH + twice, emptyList()) }
    }

    @Test
    fun aHintPlacedByTwoFamiliesIsRefused() {
        val own = PlacedHint(HintId.SAVE_REMINDER, HintSpec(HintId("own"), HintTarget.VIEWPORT, title = "own", text = "own"))
        fun placing(family: HintCatalogs.Family) =
            HintCatalogs.Family(family.models, FamilyHints(family.hints.written, listOf(own), family.hints.seenTag))
        assertThrows(IllegalArgumentException::class.java) { HintCatalogs(FakeHints.BOTH.map(::placing), emptyList()) }
    }
}
