package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.ControlPorts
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
        assertEquals("the Atari has no mouse", emptySet<Any>(), inputs)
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
        assertTrue(spec.text, "SYS → JOYSTICK PORTS plugs it in: most games read PORT 1." in spec.text)
    }
}
