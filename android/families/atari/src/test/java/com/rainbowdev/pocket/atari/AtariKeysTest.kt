package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.Modifiers
import com.rainbowdev.pocket.core.NONE
import com.rainbowdev.pocket.core.StripLayer
import com.rainbowdev.pocket.core.has
import com.rainbowdev.pocket.libretro.KeyStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Atari's keys as the screen shows them and the core reads them ([AtariKeyboard], [AtariKeys], [AtariFronts]). */
class AtariKeysTest {
    private val keyboard = AtariKeyboard

    @Test
    fun everyKeyOnTheFullKeyboardSendsAKey() {
        AtariKeys.rows.flatten().forEach { cap ->
            assertNotNull("${cap.label} sends a key", keyboard.encode(cap.action, Modifiers.NONE))
        }
    }

    @Test
    fun everySplitKeyIsOneOfItsKeys() {
        for (layer in StripLayer.entries) for (left in listOf(true, false)) {
            AtariKeys.split(layer, left, LetterLayout.ALPHABET).filter { it != NONE }.forEach { action ->
                assertTrue("$layer ${if (left) "left" else "right"}: $action", keyboard.has(action))
            }
        }
    }

    @Test
    fun itHasNoCursorKeysAndItsCapsIsTheAtarisOwnKey() {
        listOf("←", "→", "↑", "↓").forEach { assertFalse("$it isn't an Atari key", keyboard.has(it)) }
        assertEquals(KeyStroke(Retrok.CAPSLOCK), keyboard.strokeFor("CAPS"))
    }

    @Test
    fun aShiftedCharacterIsItsKeyWithShiftHeld() {
        assertEquals(KeyStroke(Retrok.ZERO + 1, Retrok.LSHIFT), keyboard.strokeFor("!"))
        assertEquals(KeyStroke(Retrok.MINUS, Retrok.LSHIFT), keyboard.strokeFor("_"))
        assertEquals(KeyStroke(Retrok.COMMA, Retrok.LSHIFT), keyboard.strokeFor("["))
        assertEquals("a letter is its key, the Atari's CAPS decides its case", KeyStroke(Retrok.A), keyboard.strokeFor("a"))
    }

    @Test
    fun theConsoleKeysAreTheCoresFunctionKeys() {
        assertEquals(KeyStroke(Retrok.F4), keyboard.strokeFor("START"))
        assertEquals(KeyStroke(Retrok.F3), keyboard.strokeFor("SELECT"))
        assertEquals(KeyStroke(Retrok.F2), keyboard.strokeFor("OPTION"))
        assertEquals(KeyStroke(Retrok.F5), keyboard.strokeFor("RESET"))
    }

    @Test
    fun theFrontsAreOnItsKeysAndLightWithTheirModifiers() {
        val fronts = AtariFronts.read(AtariModel.XE_130, romDirectory = null)
        fronts.byAction.forEach { (action, front) ->
            assertTrue("$action is a key", keyboard.has(action))
            front.marks.flatMap { it.typedWith }.forEach { modifier -> assertTrue("$modifier is a key", keyboard.has(modifier)) }
        }
        val clear = checkNotNull(fronts["<"]).marks.single()
        assertTrue("CLEAR lights with SHIFT", clear.isNext { it == "LSHIFT" })
        assertFalse("not with nothing held", clear.isNext { false })
    }
}
