package com.pocket6502.apple.disk.library

import com.pocket6502.apple.core.AppleLibrary
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.core.AppleModel.Companion.APPLE_II_GROUP
import com.pocket6502.apple.core.AppleRoms
import com.pocket6502.apple.core.AppleSlots
import com.rainbowdev.pocket.core.LastModels
import com.rainbowdev.pocket.library.DiskCatalog
import com.rainbowdev.pocket.library.GameGrouper
import com.rainbowdev.pocket.library.LibraryEdits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The model an Apple II game starts on, as the shipped catalog names it
 * (from MAME's software lists, tools/asimov/appleii/models.py): BOOT starts
 * a game on its catalog's model, whatever SYS → MODEL says, unless its page's
 * MODEL drum says otherwise.
 */
class AppleCatalogModelTest {
    private val catalog: DiskCatalog by lazy {
        DiskCatalog.of(AppleLibrary.rules.catalogAssets) { File("src/main/assets/$it").readText() }
    }

    /** The model BOOT starts [disk]'s card on for a player whose SYS → MODEL is [chosen]. */
    private fun startsOn(disk: String, chosen: AppleModel): AppleModel {
        val card = GameGrouper.build(listOf(disk), catalog, AppleLibrary.rules, AppleRoms.catalog, AppleModel.CATALOG,
            AppleSlots.ALL, LibraryEdits()).single()
        val last = LastModels.of(AppleModel.CATALOG, kept = { null }, current = chosen.storedId)
        return card.startsOn(AppleModel.CATALOG, last) as AppleModel
    }

    @Test
    fun princeOfPersiaStartsOnTheEnhancedIieForAIiPlusPlayer() {
        assertEquals("it needs a 128K IIe; a II Plus can't run it",
            AppleModel.IIE_ENHANCED, startsOn("Prince of Persia (Rebuilt from Source Code) Side A.nib", AppleModel.II_PLUS))
    }

    @Test
    fun aGameTheEnhancedIieBreaksStartsOnTheOriginalIie() {
        assertEquals("Space Eggs runs on the II, II Plus and original IIe, not the enhanced one",
            AppleModel.IIE_ORIGINAL, startsOn("Space Eggs 10k file ProDOS (san inc crack).dsk", AppleModel.IIE_ENHANCED))
    }

    @Test
    fun aGameNoIieRunsStartsOnTheIiPlus() {
        assertEquals("Choplifter's original runs on the II and II Plus only, so every release runs on the II Plus",
            AppleModel.II_PLUS, startsOn("Choplifter 18k file DOS (san inc crack).dsk", AppleModel.IIE_ENHANCED))
    }

    @Test
    fun aGameEveryModelRunsStartsOnThePlayersOwn() {
        assertEquals("Karateka runs anywhere: SYS → MODEL's II Plus stands",
            AppleModel.II_PLUS, startsOn("Karateka (includes intro).dsk", AppleModel.II_PLUS))
    }

    @Test
    fun everyModelTheShippedCatalogNamesIsAnAppleIiModelThatStartsDisks() {
        val named = catalog.games.values.mapNotNull { it.model }.toSet()
        val startDisks = AppleModel.entries.filter { it.group == APPLE_II_GROUP && it.startsPrograms }.map { it.catalogName }
        assertTrue("a name no model has would start the game on SYS → MODEL's: $named", startDisks.containsAll(named))
        assertTrue("the catalog names models (MAME's lists were read)", named.isNotEmpty())
    }
}
