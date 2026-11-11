package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.controls.KeyLabelRules
import com.rainbowdev.pocket.core.MouseControlNames
import com.rainbowdev.pocket.core.MouseControls
import com.rainbowdev.pocket.core.MouseHardware
import com.rainbowdev.pocket.core.PortInput
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.requireOneBootSlotPerFormat
import com.rainbowdev.pocket.roms.RomKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The C64's models, drives and ROMs as data. */
class C64ModelTest {
    @Test
    fun theModelsAreStoredClearOfTheApplesAndStartOnThePalC64() {
        assertEquals(listOf(64, 65, 66), C64Model.entries.map { it.storedId })
        assertEquals(C64Model.C64, C64Model.CATALOG.byStoredIdOrDefault(null))
        assertEquals(listOf(C64Model.GROUP), C64Model.CATALOG.groups)
    }

    @Test
    fun everyModelHasTwoControlPortsTakingTheStickThe1351OrPaddles() {
        for (model in C64Model.entries) {
            assertSame(C64Model.PORTS, model.controlPorts)
            assertEquals(MouseHardware.InControlPort, model.mouse)
        }
        assertEquals(listOf("CONTROL PORT 1", "CONTROL PORT 2"), C64Model.PORTS.portNames)
        assertEquals("the stick in PORT 2, as vice-libretro starts", listOf(PortOccupant.Empty, PortOccupant.Joystick(0)), C64Model.PORTS.default.occupants)
        val each = listOf(PortOccupant.Joystick(0)) + C64PortDevice.entries.map { PortOccupant.Device(it) } + PortOccupant.Empty
        for (port in 0..1) assertEquals(each, C64Model.PORTS.offers(port))
        assertEquals("the editor's group is SYS's name", MouseControls("MOUSE OR PADDLES"), C64Keyboard.mouseControls)
    }

    @Test
    fun the1351TakesTheMouseAndThePaddlesTheDial() {
        assertEquals(PortInput.Mouse, C64PortDevice.MOUSE_1351.input)
        assertEquals(PortInput.Dial, C64PortDevice.PADDLES.input)
        assertEquals(MouseControlNames.MOUSE, C64PortDevice.MOUSE_1351.controlNames)
        assertEquals(MouseControlNames("PADDLE", "PADDLE\nFIRE"), C64PortDevice.PADDLES.controlNames)
        for (device in C64PortDevice.entries) {
            for (label in listOf(device.controlNames.touchpad, device.controlNames.button)) {
                assertEquals("fits a key's face", label, KeyLabelRules.normalize(label))
            }
        }
    }

    @Test
    fun aFileBootsFromOneDriveOnly() {
        requireOneBootSlotPerFormat(C64Slots.ALL)
        assertEquals(C64Slots.PROGRAM, C64Slots.ALL.single { it.takes("game.prg") })
    }

    @Test
    fun theGameIsTheCartridgeThenTheProgramOverDriveEightsDisk() {
        assertEquals(listOf(C64Slots.CARTRIDGE, C64Slots.PROGRAM, C64Slots.DRIVE_8, C64Slots.TAPE), C64Model.C64.bootOrder)
    }

    @Test
    fun theSwapsDisksAreDriveEightsOwn() {
        assertEquals(C64Slots.DISKS, C64Slots.DRIVE_8.formats)
        assertTrue(C64Slots.DISKS.none { it in C64Slots.PROGRAMS })
    }

    @Test
    fun everyModelNeedsTheSameFourRomsAndTheDrivesOnlyForDriveEight() {
        for (model in C64Model.entries) {
            assertEquals(3, C64Roms.catalog.requiredFor(model, withMedia = emptySet()).size)
            assertEquals(C64Roms.catalog.specs, C64Roms.catalog.requiredFor(model, setOf(C64Slots.DRIVE_8.id)))
        }
        assertEquals(setOf(C64Slots.DRIVE_8.id), C64Roms.catalog.firmwareSlots(C64Model.C64))
        assertEquals("vice/DRIVES", C64Roms.placeOf(C64Roms.DRIVE))
        assertTrue(C64Roms.catalog.specs.filter { it.kind != RomKind.FIRMWARE }.all { C64Roms.placeOf(it) == "vice/C64" })
    }
}
