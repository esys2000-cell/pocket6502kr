package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Test

class GameChoiceTest {

    @Test
    fun anEntryInAGamesEditsIsItsOwnChoice() {
        assertEquals(GameChoice.Own(OrbModel.MARK_III), GameChoice.of(OrbModel.MARK_III))
    }

    @Test
    fun noEntryIsNoChoiceSoBootGoesByTheAppsRule() {
        assertEquals(GameChoice.Default, GameChoice.of<MachineModel>(null))
    }
}
