package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.LastModels
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.library.DiskCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** A game's model as Atarimania's catalog names it, on the player's own TV standard (SYS → MODEL's). */
class AtariCatalogModelTest {
    private val models = AtariModel.CATALOG

    @Test
    fun aCatalogsModelIsTheMachineOnThePlayersTv() {
        assertEquals(AtariModel.XE_130, models.catalogModel("130XE", AtariModel.XL_800))
        assertEquals("an NTSC player's 130XE is NTSC", AtariModel.XE_130_NTSC, models.catalogModel("130XE", AtariModel.XL_800_NTSC))
        assertEquals(AtariModel.ORIGINAL_800_NTSC, models.catalogModel("400/800", AtariModel.XE_130_NTSC))
        assertNull("a name the Atari hasn't", models.catalogModel("1200XL", AtariModel.XL_800))
    }

    /** In the app, after another family: an Atari game AUTO knows nothing about starts on the 130XE, the Atari's own default, not its first model. */
    @Test
    fun anAtariGameNothingSaysStartsOnThe130XE() {
        val app = ModelCatalog.combined(listOf(OrbModel.CATALOG, AtariModel.CATALOG), OrbModel.CATALOG.keyboards.profileFormat)
        assertEquals(AtariModel.XE_130, app.defaultOf(AtariModel.FAMILY))
        assertEquals(AtariModel.XE_130, LastModels.of(app, kept = { null }, current = OrbModel.DEFAULT.storedId).auto(listOf(AtariModel.GROUP)))
    }

    @Test
    fun everyModelTheShippedCatalogNamesIsOneTheAtariHas() {
        val catalog = DiskCatalog.parse(File("src/main/assets/${AtariLibrary.CATALOG}").readText())
        val names = AtariModel.entries.map { it.catalogName }.toSet()
        val unknown = catalog.games.values.mapNotNull { it.model }.filterNot { it in names }.toSet()
        assertTrue("a name no model has would start the game on SYS → MODEL's: $unknown", unknown.isEmpty())
    }
}
