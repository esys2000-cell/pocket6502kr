package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.MouseButtons
import com.rainbowdev.pocket.core.MouseButtons.Companion.NONE
import com.rainbowdev.pocket.core.MouseButtons.Companion.PRIMARY
import org.junit.Assert.assertEquals
import org.junit.Test

class MachineMouseTest {
    private data class Ev(val dx: Int, val dy: Int, val held: MouseButtons)

    private val sent = mutableListOf<Ev>()
    private var syncs = 0
    private val mouse = MachineMouse(send = { dx, dy, held -> sent += Ev(dx, dy, held) }, sync = { syncs++ })
    private val pad = mouse.hand()
    private val button = mouse.hand()
    private val right = MouseButtons(2)

    @Test
    fun aMoveWithTheButtonHeldOnTheStripDrags() {
        button.move(0, 0, PRIMARY)
        pad.move(5, 3, NONE)
        button.move(0, 0, NONE)

        assertEquals(listOf(Ev(0, 0, PRIMARY), Ev(5, 3, PRIMARY), Ev(0, 0, NONE)), sent)
    }

    @Test
    fun theButtonStaysDownUntilEveryHandLetsGo() {
        pad.move(0, 0, PRIMARY)
        button.move(0, 0, PRIMARY)
        button.move(0, 0, NONE)

        assertEquals("the pad still holds it", listOf(Ev(0, 0, PRIMARY)), sent)
        pad.move(0, 0, NONE)
        assertEquals(listOf(Ev(0, 0, PRIMARY), Ev(0, 0, NONE)), sent)
    }

    @Test
    fun handsHoldingDifferentButtonsHoldBoth() {
        pad.move(0, 0, PRIMARY)
        button.move(0, 0, right)
        pad.move(0, 0, NONE)

        assertEquals(listOf(Ev(0, 0, PRIMARY), Ev(0, 0, PRIMARY + right), Ev(0, 0, right)), sent)
    }

    @Test
    fun aDoubleClickGoesThroughWhenNoOtherHandHolds() {
        pad.move(0, 0, PRIMARY)
        pad.move(0, 0, NONE); pad.move(0, 0, PRIMARY); pad.move(0, 0, NONE)

        assertEquals(listOf(Ev(0, 0, PRIMARY), Ev(0, 0, NONE), Ev(0, 0, PRIMARY), Ev(0, 0, NONE)), sent)
    }

    @Test
    fun noSyncWhileAnyHandHoldsAButton() {
        pad.sync()
        button.move(0, 0, right)
        pad.sync()

        assertEquals(1, syncs)
    }
}
