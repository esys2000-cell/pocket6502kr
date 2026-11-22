package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.PortInput
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.deviceInputs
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

class AtariHintsTest {
    private val catalog = HintCatalogs(listOf(HintCatalogs.Family(AtariModel.CATALOG, AtariHints.FAMILY)), emptyList()).of(AtariModel.XE_130)

    @Test
    fun itWritesTheHintsItsMachinesCanShowAndNoMouses() {
        val inputs = AtariModel.CATALOG.all.flatMapTo(HashSet()) { it.deviceInputs }
        assertEquals("the Atari has paddles, and no mouse", setOf(PortInput.Dial), inputs)
        assertEquals(HintCatalog.writtenBy(inputs), AtariHints.FAMILY.written.keys)
        assertTrue(catalog.none { it.id == HintId.STRIP_TOUCHPAD || it.id == HintId.MOUSE_ON_PICTURE })
    }

    @Test
    fun itsTextsAreShownOnTheAtarisAndSeenApart() {
        val lists = catalog.single { it.id == HintId.WORDS_LISTS }
        assertEquals("${HintId.WORDS_LISTS.key}.atari", lists.seenKey)
    }

    @Test
    fun aJoystickInNoPortSaysWhereToPlugItIn() {
        val nothing = ControlPorts(AtariPorts.XL, listOf(PortOccupant.Empty, PortOccupant.Empty))
        fun next(ports: ControlPorts) =
            HintRules.next(HintSignals(front = HintLayer.GAME, unplugged = ports.unplugged), setOf(HintTarget.STRIP_JOYSTICK), emptySet(), catalog)?.id
        assertEquals(HintId("atari_joystick_unplugged"), next(nothing))
        assertNull("as the Atari starts, it's in port 1", next(AtariPorts.XL.default))
        val spec = catalog.single { it.id.key == "atari_joystick_unplugged" }
        assertTrue("in amber: something isn't working", spec.warning)
        assertTrue(spec.text, "Plug it in with SYS → CONTROLLER PORTS. Most games read PORT 1." in spec.text)
    }

    @Test
    fun paddlesInNoPortSayWhereToPlugThemInBeforeHowToTurnTheDial() {
        fun next(ports: ControlPorts) =
            HintRules.next(HintSignals(front = HintLayer.GAME, unplugged = ports.unplugged), setOf(HintTarget.STRIP_DIAL), emptySet(), catalog)?.id
        assertEquals("as the Atari starts, no port has them", HintId("atari_paddles_unplugged"), next(AtariPorts.XL.default))
        val plugged = AtariPorts.XL.default.with(1, PortOccupant.Device(AtariPortDevice.PADDLES))
        assertEquals("plugged in, the shared hint says how the dial turns", HintId.STRIP_DIAL, next(plugged))
        val spec = catalog.single { it.id.key == "atari_paddles_unplugged" }
        assertTrue("in amber: something isn't working", spec.warning)
        assertTrue(spec.text, "Plug them in with SYS → CONTROLLER PORTS. Most paddle games read PORT 1." in spec.text)
    }

    @Test
    fun theRecordersHintComesWithATapeInThenItsKeysSayTheAtariRunsTheMotor() {
        fun due(tapeIn: Boolean) = HintRules.next(
            HintSignals(front = HintLayer.GAME, running = true, playingDisk = true, tapeInDeck = tapeIn),
            setOf(HintTarget.DRIVE_LIGHTS), emptySet(), catalog
        )?.id
        assertEquals("before SWAP QUICKLY on the same lights", HintId("atari_tape_deck"), due(tapeIn = true))
        assertEquals("no tape: its keys aren't in the menu", HintId.QUICK_SWAP, due(tapeIn = false))

        val inTheMenu = HintRules.next(HintSignals(front = HintLayer.DIALOG), setOf(HintTarget.TAPE_DECK_KEYS), emptySet(), catalog)?.id
        assertEquals("the keys' own, once the menu shows them", HintId("atari_tape_keys"), inTheMenu)
        val text = catalog.single { it.id.key == "atari_tape_keys" }.text
        assertTrue("it says the real recorder's rule: $text", "The tape only moves while the motor is on, even when winding" in text)
    }
}
