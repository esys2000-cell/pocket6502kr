package com.rainbowdev.pocket.design.components

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class FocusNetTest {
    private val net = FocusNet()

    @Test
    fun theNetWaitsWhileALandingIsAnnouncedAndNotDone() {
        val landing = net.expect()
        assertEquals("one under way: the net waits", 1, net.underWay)
        landing.done()
        assertEquals(0, net.underWay)
    }

    @Test
    fun aLandingDoneTwiceCountsOnce() {
        val first = net.expect()
        net.expect()
        first.done()
        first.done()
        assertEquals("the other is still under way", 1, net.underWay)
    }

    @Test
    fun aLandingThatFailsIsStillDone() {
        runCatching { runBlocking { net.landing { error("the row wasn't there") } } }
        assertEquals("else the net would wait for it for ever", 0, net.underWay)
    }

    @Test
    fun noNetNoAnnouncing() = runBlocking {
        var landed = false
        val none: FocusNet? = null
        none.landing { landed = true }
        assertEquals(true, landed)
    }
}
