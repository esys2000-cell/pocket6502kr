package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.DialPort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MachineDialTest {
    private val sent = mutableListOf<Pair<Float, Boolean>>()
    private val dial = MachineDial(send = { turn, firing -> sent += turn to firing })

    @Test
    fun itStartsInTheMiddleAndSendsEachTurnWithTheFire() {
        assertEquals(DialPort.MIDDLE, dial.turn.value)
        dial.turnTo(0.25f)
        dial.turnTo(0.25f)
        assertEquals("the same turn again sends nothing", listOf(0.25f to false), sent)
        assertEquals(0.25f, dial.turn.value)
    }

    @Test
    fun theFireStaysDownUntilEveryButtonLetsGo() {
        val left = dial.fireButton()
        val right = dial.fireButton()
        left.press(true)
        right.press(true)
        dial.turnTo(0.75f)
        left.press(false)
        assertEquals("the right one still holds it", listOf(DialPort.MIDDLE to true, 0.75f to true), sent)
        right.press(false)
        assertEquals(0.75f to false, sent.last())
    }

    @Test
    fun itTurnsOnlyFromZeroToOne() {
        assertThrows(IllegalArgumentException::class.java) { dial.turnTo(1.5f) }
    }
}
