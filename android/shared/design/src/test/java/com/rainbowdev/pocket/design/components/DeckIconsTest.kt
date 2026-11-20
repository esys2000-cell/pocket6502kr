package com.rainbowdev.pocket.design.components

import com.rainbowdev.pocket.core.TapeKey
import org.junit.Assert.assertEquals
import org.junit.Test

class DeckIconsTest {
    @Test
    fun everyKeyThatLatchesHasAnIconAndTheCountersButtonNone() {
        assertEquals(listOf(TapeKey.PLAY, TapeKey.STOP, TapeKey.REWIND, TapeKey.FORWARD), TapeKey.LATCHING)
        assertEquals(TapeKey.LATCHING.toSet(), DeckIcons.BY_KEY.keys)
    }
}
