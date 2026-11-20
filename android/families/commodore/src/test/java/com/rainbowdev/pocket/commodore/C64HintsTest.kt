package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.design.hints.HintCatalog
import com.rainbowdev.pocket.design.hints.HintCatalogs
import com.rainbowdev.pocket.design.hints.HintId
import com.rainbowdev.pocket.design.hints.HintLayer
import com.rainbowdev.pocket.design.hints.HintRules
import com.rainbowdev.pocket.design.hints.HintSignals
import com.rainbowdev.pocket.design.hints.HintTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class C64HintsTest {
    @Test
    fun itWritesEveryHintLeftToAFamilyAndNoOther() {
        assertEquals(HintCatalog.FAMILY_WRITTEN, C64Hints.FAMILY.written.keys)
    }

    @Test
    fun itsTextsAreShownOnTheC64sAndSeenApart() {
        val catalogs = HintCatalogs(listOf(HintCatalogs.Family(C64Model.CATALOG, C64Hints.FAMILY)), emptyList())
        val lists = catalogs.of(C64Model.C64).single { it.id == HintId.WORDS_LISTS }
        assertEquals(C64Hints.FAMILY.written.getValue(HintId.WORDS_LISTS), lists.text)
        assertEquals("${HintId.WORDS_LISTS.key}.c64", lists.seenKey)
    }

    private val catalog = HintCatalogs(listOf(HintCatalogs.Family(C64Model.CATALOG, C64Hints.FAMILY)), emptyList()).of(C64Model.C64)
    private val ports = C64Model.PORTS
    private val nothing = ControlPorts(ports, listOf(PortOccupant.Empty, PortOccupant.Empty))
    private val mouse = PortOccupant.Device(C64PortDevice.MOUSE_1351)
    private val paddles = PortOccupant.Device(C64PortDevice.PADDLES)

    /** The first hint due with [ports] in and [target] on the strip, none seen yet. */
    private fun next(ports: ControlPorts, target: HintTarget): HintId? =
        HintRules.next(HintSignals(front = HintLayer.GAME, unplugged = ports.unplugged), setOf(target), emptySet(), catalog)?.id

    @Test
    fun aJoystickWithNothingInAPortSaysSo() {
        assertEquals(HintId("c64_joystick_unplugged"), next(nothing, HintTarget.STRIP_JOYSTICK))
        assertNull("plugged into port 1, it works", next(nothing.with(0, PortOccupant.Joystick(0)), HintTarget.STRIP_JOYSTICK))
        assertNull("as the C64 starts, it's in port 2", next(ports.default, HintTarget.STRIP_JOYSTICK))
        val text = catalog.single { it.id.key == "c64_joystick_unplugged" }.text
        assertTrue("it names the port the joystick starts in: $text", "most games read CONTROL PORT 2." in text)
    }

    @Test
    fun aTouchpadSaysTheMouseIsntInBeforeHowToUseIt() {
        assertEquals(HintId("c64_mouse_unplugged"), next(ports.default, HintTarget.STRIP_TOUCHPAD))
        assertEquals("with the 1351 in", HintId.STRIP_TOUCHPAD, next(ports.default.with(0, mouse), HintTarget.STRIP_TOUCHPAD))
    }

    @Test
    fun aDialSaysThePaddlesArentInBeforeHowToTurnIt() {
        assertEquals(HintId("c64_paddles_unplugged"), next(ports.default, HintTarget.STRIP_DIAL))
        assertEquals("with the paddles in", HintId.STRIP_DIAL, next(ports.default.with(0, paddles), HintTarget.STRIP_DIAL))
    }

    @Test
    fun theyAreWarningsThatNameWhereToPlugIn() {
        val unplugged = catalog.filter { it.id.key.endsWith("_unplugged") }
        assertEquals(3, unplugged.size)
        unplugged.forEach { spec ->
            assertTrue("${spec.id.key} is in amber: something isn't working", spec.warning)
            assertTrue("${spec.id.key} says where to plug in", "SYS → ${ports.title}" in spec.text)
        }
    }

    @Test
    fun theDatasettesHintComesWithATapeInThenItsKeysSayStopBeforeWinding() {
        fun due(tapeIn: Boolean) = HintRules.next(
            HintSignals(front = HintLayer.GAME, running = true, playingDisk = true, tapeInDeck = tapeIn),
            setOf(HintTarget.DRIVE_LIGHTS), emptySet(), catalog
        )?.id
        assertEquals("before SWAP QUICKLY on the same lights", HintId("c64_tape_deck"), due(tapeIn = true))
        assertEquals("no tape: its keys aren't in the menu", HintId.QUICK_SWAP, due(tapeIn = false))

        val inTheMenu = HintRules.next(HintSignals(front = HintLayer.DIALOG), setOf(HintTarget.TAPE_DECK_KEYS), emptySet(), catalog)?.id
        assertEquals("the keys' own, once the menu shows them", HintId("c64_tape_keys"), inTheMenu)
        val text = catalog.single { it.id.key == "c64_tape_keys" }.text
        assertTrue("it says the real deck's rule: $text", "press STOP before rewinding or winding on" in text)
    }
}
