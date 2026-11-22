package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.OrbRom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RomNoteTest {

    private val choices = OrbRom.entries
    private val both = OrbRom.entries.toSet()

    @Test
    fun aGameWithNoChoicesHasNoNote() {
        assertNull(RomNote.of(emptyList(), chosen = GameChoice.Default, needs = null, available = both))
    }

    @Test
    fun aChosenRomIsTheOneEvenWhenAutoWouldPickAnother() {
        assertEquals(RomNote.Chosen(OrbRom.ROM_A, missing = false), RomNote.of(choices, GameChoice.Own(OrbRom.ROM_A), needs = OrbRom.ROM_B, available = both))
    }

    @Test
    fun aChosenRomNotInTheFolderIsMissing() {
        assertEquals(RomNote.Chosen(OrbRom.ROM_A, missing = true), RomNote.of(choices, GameChoice.Own(OrbRom.ROM_A), needs = null, available = setOf(OrbRom.ROM_B)))
    }

    @Test
    fun onAutoTheRomTheReleaseNeedsWinsOverTheFirstThere() {
        assertEquals(RomNote.Needed(OrbRom.ROM_A, missing = false), RomNote.of(choices, GameChoice.Default, needs = OrbRom.ROM_A, available = both))
    }

    @Test
    fun onAutoANeededRomNotThereIsMissingRatherThanReplaced() {
        assertEquals("BOOT can't start it on another", RomNote.Needed(OrbRom.ROM_A, missing = true),
            RomNote.of(choices, GameChoice.Default, needs = OrbRom.ROM_A, available = setOf(OrbRom.ROM_B)))
    }

    @Test
    fun onAutoWithNoNeedItIsTheFirstChoiceThere() {
        assertEquals("the newest when both are", RomNote.First(OrbRom.ROM_B), RomNote.of(choices, GameChoice.Default, needs = null, available = both))
        assertEquals("else the other", RomNote.First(OrbRom.ROM_A), RomNote.of(choices, GameChoice.Default, needs = null, available = setOf(OrbRom.ROM_A)))
    }

    @Test
    fun onAutoWithNoneThereThereIsNothingToSay() {
        assertNull(RomNote.of(choices, GameChoice.Default, needs = null, available = emptySet()))
    }
}
