package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.KitPortDevice
import com.rainbowdev.pocket.core.PortOccupant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What SYS → CONTROL PORTS says, on the Kit's two ports. */
class ControlPortsMenuTest {
    private val stick = PortOccupant.Joystick(0)
    private val mouse = PortOccupant.Device(KitPortDevice.MOUSE)
    private val dials = PortOccupant.Device(KitPortDevice.DIALS)
    private val empty = PortOccupant.Empty

    private fun kit(first: PortOccupant, second: PortOccupant) = ControlPorts(KitModel.PORTS, listOf(first, second))

    @Test
    fun eachChoiceSaysWhatElseItDoes() {
        val both = kit(mouse, stick)
        assertEquals("IN NOW", plugNote(both, 0, mouse))
        assertEquals("MOVES FROM KIT PORT 2 · KIT MOUSE COMES OUT", plugNote(both, 0, stick))
        assertEquals("KIT MOUSE COMES OUT OF KIT PORT 1 · JOYSTICK COMES OUT", plugNote(both, 1, dials))
        assertEquals("KIT MOUSE COMES OUT", plugNote(both, 0, empty))
        assertNull("nothing else happens", plugNote(kit(empty, stick), 0, mouse))
    }

    @Test
    fun aDeviceThatTurnsTheStickOffSaysSoOnlyWhenTheStickStaysIn() {
        assertEquals("JOYSTICK OFF WHILE IN", plugNote(kit(empty, stick), 0, dials))
        assertEquals("KIT MOUSE COMES OUT", plugNote(kit(mouse, empty), 0, dials))
        assertEquals("the stick out, not off", "MOVES FROM KIT PORT 1 · JOYSTICK COMES OUT", plugNote(kit(dials, stick), 1, dials))
    }

    @Test
    fun aStickADeviceHasOffShowsOff() {
        val off = kit(dials, stick)
        assertEquals("JOYSTICK · OFF", occupantValue(off, stick))
        assertEquals("KIT DIALS", occupantValue(off, dials))
        assertEquals("JOYSTICK", occupantValue(kit(mouse, stick), stick))
        assertEquals("NOTHING", occupantValue(kit(empty, stick), empty))
    }
}
