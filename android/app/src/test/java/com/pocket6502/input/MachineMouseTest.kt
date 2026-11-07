package com.pocket6502.input

import org.junit.Assert.assertEquals
import org.junit.Test

class MachineMouseTest {
    private data class Ev(val dx: Int, val dy: Int, val down: Boolean)

    private val sent = mutableListOf<Ev>()
    private var syncs = 0
    private val mouse = MachineMouse(send = { dx, dy, down -> sent += Ev(dx, dy, down) }, sync = { syncs++ })
    private val pad = mouse.hand()
    private val button = mouse.hand()

    @Test
    fun aMoveWithTheButtonHeldOnTheStripDrags() {
        button.move(0, 0, true)
        pad.move(5, 3, false)
        button.move(0, 0, false)

        assertEquals(listOf(Ev(0, 0, true), Ev(5, 3, true), Ev(0, 0, false)), sent)
    }

    @Test
    fun theButtonStaysDownUntilEveryHandLetsGo() {
        pad.move(0, 0, true)
        button.move(0, 0, true)
        button.move(0, 0, false)

        assertEquals("the pad still holds it", listOf(Ev(0, 0, true)), sent)
        pad.move(0, 0, false)
        assertEquals(listOf(Ev(0, 0, true), Ev(0, 0, false)), sent)
    }

    @Test
    fun aDoubleClickGoesThroughWhenNoOtherHandHolds() {
        pad.move(0, 0, true)
        pad.move(0, 0, false); pad.move(0, 0, true); pad.move(0, 0, false)

        assertEquals(listOf(Ev(0, 0, true), Ev(0, 0, false), Ev(0, 0, true), Ev(0, 0, false)), sent)
    }

    @Test
    fun noSyncWhileAnyHandHoldsTheButton() {
        pad.sync()
        button.move(0, 0, true)
        pad.sync()

        assertEquals(1, syncs)
    }
}
