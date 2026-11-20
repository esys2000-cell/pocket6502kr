package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.TapeKey
import com.rainbowdev.pocket.core.TapeKeyResult
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: with no tape in, the datasette shows nothing to the TAPE light's menu, and its keys do nothing. */
@Category(PcHostTest::class)
class C64TapeDeckEmptyTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aDeckWithNoTapeShowsNothingAndRefusesItsKeys() {
        c64.start()
        c64.awaitScreen("READY.")
        val deck = checkNotNull(c64.engine.capabilities.tapeDeck)
        assertNull("no tape in: the menu offers no keys", deck.now())
        assertTrue(deck.press(TapeKey.PLAY) is TapeKeyResult.Refused)
    }
}
