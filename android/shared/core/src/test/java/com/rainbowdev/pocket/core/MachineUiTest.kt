package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MachineUiTest {

    private fun on(model: MachineModel) = MachineUi(
        model = model,
        lastModels = LastModels.of(OrbModel.CATALOG, kept = { null }, current = model.storedId),
        videoMode = OrbVideoMode.SHARP
    )

    @Test
    fun aBuiltInMouseIsAlwaysIn() {
        assertTrue(on(OrbModel.GRAND).mouseIn)
    }

    @Test
    fun aModelWithoutAMouseHasNoneIn() {
        assertFalse(on(OrbModel.MARK_III).mouseIn)
    }

    private fun kitWith(vararg occupants: PortOccupant) =
        on(KitModel.ONE).copy(pickedControlPorts = ControlPorts(KitModel.PORTS, occupants.toList()))

    @Test
    fun aDeviceTakingTheMouseIsTheMouseIn() {
        val kit = kitWith(PortOccupant.Device(KitPortDevice.MOUSE), PortOccupant.Joystick(0))
        assertTrue(kit.mouseIn)
        assertEquals(1, kit.stickPort)
    }

    @Test
    fun theModelsPortsStartAsItSays() {
        val kit = on(KitModel.ONE)
        assertEquals(KitModel.PORTS.default, kit.controlPorts)
        assertFalse(kit.mouseIn)
        assertEquals(1, kit.stickPort)
    }

    @Test
    fun anUnpluggedStickDrivesNoPort() {
        assertNull(kitWith(PortOccupant.Empty, PortOccupant.Empty).stickPort)
        assertEquals("a model without control ports: its one", 0, on(OrbModel.MARK_III).stickPort)
    }

    @Test
    fun whatNoPortTakesIsUnplugged() {
        assertEquals(setOf(PortInput.Mouse, PortInput.Dial), on(KitModel.ONE).unpluggedInputs)
        assertEquals(setOf(PortInput.Stick(0), PortInput.Dial), kitWith(PortOccupant.Device(KitPortDevice.MOUSE), PortOccupant.Empty).unpluggedInputs)
        assertEquals("a model without control ports has nothing to plug in", emptySet<PortInput>(), on(OrbModel.MARK_III).unpluggedInputs)
    }

    @Test
    fun aPickIsForItsOwnPortsOnly() {
        val kit = kitWith(PortOccupant.Device(KitPortDevice.MOUSE), PortOccupant.Empty)
        assertNull("no control ports", kit.copy(model = OrbModel.MARK_III).controlPorts)
        assertEquals("other ports", OrbModel.GRAND_PORTS.default, kit.copy(model = OrbModel.GRAND).controlPorts)
        assertEquals(kit.pickedControlPorts, kit.copy(model = OrbModel.MARK_III).copy(model = KitModel.ONE).controlPorts)
    }
}
