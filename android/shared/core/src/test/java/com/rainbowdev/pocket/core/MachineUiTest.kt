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

    @Test
    fun aPortDeviceGoesInThePortTheStickIsntIn() {
        val kit = on(KitModel.ONE).copy(pickedPortDevice = KitPortDevice.MOUSE.index)
        assertTrue(kit.mouseIn)
        assertEquals(PluggedIn(KitPortDevice.MOUSE.index, port = 0), kit.plugged)
        assertEquals(PluggedIn(KitPortDevice.MOUSE.index, port = 1), kit.copy(pickedJoystickPort = 0).plugged)
    }

    @Test
    fun withNoPortDeviceInThereIsNoMouse() {
        val kit = on(KitModel.ONE)
        assertFalse(kit.mouseIn)
        assertNull(kit.plugged)
        assertEquals("where one would go", 0, kit.portDevicePort)
        assertNull("not one of the Kit's", kit.copy(pickedPortDevice = 9).portDevice)
    }

    @Test
    fun theStripsMouseControlsAreNamedByTheDeviceIn() {
        val kit = on(KitModel.ONE)
        assertEquals(MouseControlNames.MOUSE, kit.mouseControlNames)
        assertEquals(KitPortDevice.DIALS.controlNames, kit.copy(pickedPortDevice = KitPortDevice.DIALS.index).mouseControlNames)
        assertEquals("a built-in mouse", MouseControlNames.MOUSE, on(OrbModel.GRAND).mouseControlNames)
    }

    @Test
    fun aModelThatTakesNoPortDeviceKeepsThePickForOneThatDoes() {
        val mark = on(OrbModel.MARK_III).copy(pickedPortDevice = KitPortDevice.MOUSE.index)
        assertNull(mark.portDevice)
        assertNull(mark.plugged)
        assertNull(mark.portDevicePort)
        assertEquals(KitPortDevice.MOUSE, mark.copy(model = KitModel.ONE).portDevice)
    }
}
