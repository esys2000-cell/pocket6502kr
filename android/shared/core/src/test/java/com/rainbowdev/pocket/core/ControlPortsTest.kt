package com.rainbowdev.pocket.core

import com.rainbowdev.pocket.core.PortOccupant.Device
import com.rainbowdev.pocket.core.PortOccupant.Empty
import com.rainbowdev.pocket.core.PortOccupant.Joystick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ControlPortsTest {
    private val kit = KitModel.PORTS
    private val mouse = Device(KitPortDevice.MOUSE)
    private val dials = Device(KitPortDevice.DIALS)
    private val pen = Device(KitPortDevice.PEN)
    private val stick = Joystick(0)

    private fun kitWith(vararg occupants: PortOccupant) = ControlPorts(kit, occupants.toList())

    /** A light pen: it fits only the first port, and takes the mouse, as VICE's do. */
    private object Pen : PortDeviceChoice {
        override val index = 7
        override val storedName = "pen"
        override val label = "PEN"
        override val shortLabel = "PEN"
        override val input: PortInput = PortInput.Mouse
        override fun fits(port: Int) = port == 0
    }

    /** Four ports and two sticks, as an Atari 800's with two players. */
    private val four = ControlPortHardware(
        id = "four", title = "PORTS", portNames = listOf("1", "2", "3", "4"), sticks = 2,
        devices = listOf(Pen), startsWith = listOf(Joystick(0), Joystick(1), Empty, Empty)
    )

    @Test
    fun theyStartAsTheModelSays() {
        assertEquals(listOf(Empty, stick), kit.default.occupants)
        assertEquals(1, kit.default.portOf(PortInput.Stick(0)))
        assertNull(kit.default.portOf(PortInput.Mouse))
    }

    @Test
    fun theirInputsAreEachStickAndEachDevicesInput() {
        assertEquals(setOf(PortInput.Stick(0), PortInput.Mouse, PortInput.Dial), kit.inputs)
        assertEquals("the pen takes the mouse: it adds no input of its own", setOf(PortInput.Stick(0), PortInput.Stick(1), PortInput.Mouse), four.inputs)
    }

    @Test
    fun whatNothingInTakesIsUnplugged() {
        assertEquals("as it starts, only the stick is in", setOf(PortInput.Mouse, PortInput.Dial), kit.default.unplugged)
        assertEquals(setOf(PortInput.Stick(0), PortInput.Mouse, PortInput.Dial), kitWith(Empty, Empty).unplugged)
        assertEquals("the pen takes the mouse", setOf(PortInput.Stick(0), PortInput.Dial), kitWith(pen, Empty).unplugged)
        assertEquals("both devices in leave the stick out", setOf(PortInput.Stick(0)), kitWith(mouse, dials).unplugged)
    }

    @Test
    fun theJoystickMovesAndLeavesItsPortEmpty() {
        // The user's example: the 1351 in port 1, the joystick in port 2; JOYSTICK for port 1.
        assertEquals(kitWith(stick, Empty), kitWith(mouse, stick).with(0, stick))
    }

    @Test
    fun whatWasInAPortComesOut() {
        assertEquals(kitWith(Empty, mouse), kitWith(Empty, stick).with(1, mouse))
    }

    @Test
    fun aDeviceTakesItsInputFromTheOneUsingIt() {
        assertEquals(kitWith(Empty, pen), kitWith(mouse, stick).with(1, pen))
    }

    @Test
    fun theMouseAndTheDialAreDifferentInputs() {
        assertEquals(kitWith(mouse, dials), kitWith(mouse, stick).with(1, dials))
        assertEquals(1, kitWith(mouse, dials).portOf(PortInput.Dial))
    }

    @Test
    fun occupantsOnDifferentInputsAreIndependent() {
        val both = kitWith(mouse, stick)
        assertEquals(listOf(0 to KitPortDevice.MOUSE), both.devices)
        assertEquals(kitWith(mouse, Empty), both.with(1, Empty))
        val pen = Device(Pen)
        assertEquals(
            ControlPorts(four, listOf(pen, Joystick(1), Joystick(0), Empty)),
            ControlPorts(four, listOf(pen, Joystick(1), Empty, Joystick(0))).with(2, Joystick(0))
        )
    }

    @Test
    fun bothPortsCanBeEmpty() {
        val none = kitWith(stick, Empty).with(0, Empty)
        assertEquals(kitWith(Empty, Empty), none)
        assertNull(none.portOf(PortInput.Stick(0)))
    }

    @Test
    fun aDeviceGoesOnlyInThePortsItFits() {
        assertEquals(listOf(Joystick(0), Joystick(1), Device(Pen), Empty), four.offers(0))
        assertEquals(listOf(Joystick(0), Joystick(1), Empty), four.offers(1))
        assertThrows(IllegalArgumentException::class.java) { four.default.with(1, Device(Pen)) }
    }

    @Test
    fun severalSticksAreNumbered() {
        assertEquals("JOYSTICK 2", four.label(Joystick(1)))
        assertEquals("JOYSTICK", kit.label(stick))
        assertEquals("NOTHING", kit.label(Empty))
        assertEquals("KIT MOUSE", kit.label(mouse))
        assertEquals("JOY 2", four.shortLabel(Joystick(1)))
        assertEquals("JOY", kit.shortLabel(stick))
        assertEquals("–", kit.shortLabel(Empty))
        assertEquals("MOUSE", kit.shortLabel(mouse))
    }

    @Test
    fun onePortIsAChoiceOfWhatsInIt() {
        val one = ControlPortHardware("one", "PORT", listOf("CONTROL PORT"), sticks = 1, devices = emptyList(), startsWith = listOf(stick))
        assertEquals(listOf(stick, Empty), one.offers(0))
        assertEquals(listOf(Empty), one.default.with(0, Empty).occupants)
    }

    @Test
    fun whatsKeptReadsBack() {
        val ports = kitWith(mouse, stick)
        assertEquals(listOf("kit-mouse", "joystick-1"), ports.stored)
        assertEquals(ports, kit.resolve(ports.stored))
    }

    @Test
    fun whatIsntForThesePortsReadsAsTheirStart() {
        for (stored in listOf(null, listOf("empty"), listOf("empty", "joystick-3"), listOf("kit-mouse", "kit-pen"), listOf("pen", "empty"))) {
            assertEquals("$stored", kit.default, kit.resolve(stored))
        }
    }

    @Test
    fun twoOccupantsOnOneInputAreRefused() {
        assertThrows(IllegalArgumentException::class.java) { kitWith(mouse, pen) }
        assertThrows(IllegalArgumentException::class.java) { kitWith(stick, stick) }
    }

    @Test
    fun eachPortHasAnOccupant() {
        assertThrows(IllegalArgumentException::class.java) { kitWith(stick) }
    }

    @Test
    fun whatAChoiceDoesIsSaidBeforehand() {
        val both = kitWith(mouse, stick)
        assertEquals("the user's example", PlugOutcome(from = 1, out = listOf(0 to mouse)), both.outcomeOf(0, stick))
        assertEquals("its input moves", PlugOutcome(from = null, out = listOf(0 to mouse, 1 to stick)), both.outcomeOf(1, pen))
        assertEquals(PlugOutcome(from = null, out = listOf(1 to stick)), both.outcomeOf(1, Empty))
        assertEquals("already in", PlugOutcome(from = null, out = emptyList()), both.outcomeOf(0, mouse))
        assertEquals("nothing comes out of an empty port", PlugOutcome(from = null, out = emptyList()), kitWith(Empty, stick).outcomeOf(0, Empty))
    }

    @Test
    fun aStoredNameIsOneOccupants() {
        val clash = object : PortDeviceChoice by KitPortDevice.MOUSE {
            override val storedName = "empty"
        }
        assertThrows(IllegalArgumentException::class.java) {
            ControlPortHardware("clash", "PORTS", listOf("1"), sticks = 1, devices = listOf(clash), startsWith = listOf(Empty))
        }
    }

    @Test
    fun aDeviceFitsAPort() {
        val nowhere = object : PortDeviceChoice by Pen {
            override fun fits(port: Int) = false
        }
        assertThrows(IllegalArgumentException::class.java) {
            ControlPortHardware("nowhere", "PORTS", listOf("1"), sticks = 1, devices = listOf(nowhere), startsWith = listOf(Empty))
        }
    }
}
