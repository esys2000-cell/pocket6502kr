package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.AppLog
import com.rainbowdev.pocket.core.EngineRig
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.core.TapeDeckNow
import com.rainbowdev.pocket.core.TapeDeckShown
import com.rainbowdev.pocket.core.TapeKey
import com.rainbowdev.pocket.core.TapeKeyResult
import com.rainbowdev.pocket.core.TapeMotion
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TapeDeckControlsTest {
    private val rig = EngineRig()
    private val shown = ScreenPart.of<TapeDeckShown?>(null)
    private val logged = mutableListOf<String>()
    private val log = object : AppLog {
        override fun info(message: String) { logged += message }
        override fun warn(message: String, error: Throwable?) { logged += message }
    }
    private val deck = TapeDeckControls(rig.machine, shown, log)

    @After
    fun tearDown() = rig.close()

    @Test
    fun theDeckShowsAsThePollFindsIt() {
        val playing = TapeDeckShown(OrbSlots.TAPE.id, TapeDeckNow(TapeMotion.PLAYING, 12))
        deck.show(playing)
        assertEquals(playing, shown.current)
        deck.show(null)
        assertNull("no machine with a deck", shown.current)
    }

    @Test
    fun aKeyPressedShowsTheDeckAsTheMachineHasItStraightAfter() = runBlocking {
        rig.start()
        rig.engine.deck = TapeDeckNow(TapeMotion.REWINDING, 40)
        deck.press(TapeKey.REWIND)
        assertEquals("tape REWIND", rig.engine.calls.last())
        assertEquals(TapeDeckShown(OrbSlots.TAPE.id, TapeDeckNow(TapeMotion.REWINDING, 40)), shown.current)
        assertTrue("on the control thread", rig.engine.threads.last().startsWith("EmulatorControl"))
    }

    @Test
    fun aKeyTheDeckRefusesIsLoggedAndChangesNothing() = runBlocking {
        rig.start()
        rig.engine.deck = TapeDeckNow(TapeMotion.STOPPED, 0)
        rig.engine.tapeKeyResult = TapeKeyResult.Refused("no tape in")
        deck.press(TapeKey.PLAY)
        assertEquals(listOf("tape PLAY refused: no tape in"), logged)
        assertEquals(TapeMotion.STOPPED, shown.current?.now?.motion)
    }
}
