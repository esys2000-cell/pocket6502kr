package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What a game's page says it starts on ([StartsOn]): SYS, or AUTO when its catalog names its model. */
class StartsOnTest {
    private fun starts(catalog: OrbModel?, own: GameChoice<OrbModel> = GameChoice.Default) = StartsOn(
        models = OrbModel.entries.filter { it.group == OrbModel.MARK_GROUP },
        model = own,
        catalogModel = catalog,
        startsOn = (own as? GameChoice.Own)?.value ?: catalog ?: OrbModel.DEFAULT,
        roms = emptyList(), rom = GameChoice.Default, romNote = null, romFiles = { emptyList() }
    )

    @Test
    fun withNoCatalogModelTheDefaultIsSys() {
        val sys = starts(catalog = null)
        assertEquals("SYS", sys.modelDefault)
        assertEquals("Starts on the ${OrbModel.DEFAULT.label}, the model chosen in SYS → MODEL", sys.modelCaption)
    }

    @Test
    fun withACatalogModelTheDefaultIsTheGamesAndSaysWhy() {
        val game = starts(catalog = OrbModel.MARK_III)
        assertEquals("AUTO", game.modelDefault)
        assertEquals("AUTO starts it on the ${OrbModel.MARK_III.label}, which every version of this game runs on", game.modelCaption)
    }

    @Test
    fun aChosenModelNeedsNoWords() {
        assertNull(starts(catalog = OrbModel.MARK_III, own = GameChoice.Own(OrbModel.MARK_I)).modelCaption)
    }
}
