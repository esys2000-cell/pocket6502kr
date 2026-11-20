package com.rainbowdev.pocket.commodore

import android.view.KeyEvent
import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.Modifiers
import com.rainbowdev.pocket.core.NONE
import com.rainbowdev.pocket.core.PhysicalKeyResult
import com.rainbowdev.pocket.core.StripLayer
import com.rainbowdev.pocket.core.has
import com.rainbowdev.pocket.libretro.KeyStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The C64's keyboard: its keys, as the core's positional keymap has them, and its typing. */
class C64KeyboardTest {
    private val keyboard = C64Keyboard
    private val caps = keyboard.keys.rows.flatten()

    @Test
    fun everyKeyOnTheScreenIsOneOfItsActionsAndSendsAKey() {
        assertEquals(caps.size, caps.map { it.action }.toSet().size)
        caps.forEach { cap ->
            assertTrue(cap.action, keyboard.has(cap.action))
            assertNotNull(cap.action, keyboard.encode(cap.action, Modifiers.NONE))
        }
    }

    @Test
    fun whatAKeyShowsAboveItIsWhatShiftAndItType() {
        val shiftedCaps = caps.filter { it.shifted != null }
        assertEquals(14, shiftedCaps.size)
        shiftedCaps.forEach { cap ->
            val key = keyboard.strokeFor(cap.action)!!.key
            assertEquals(cap.action, KeyStroke(key, Retrok.LSHIFT), keyboard.strokeFor(cap.shifted!!))
        }
    }

    @Test
    fun aShiftedCharacterIsItsKeyWithShiftHeld() {
        assertEquals(KeyStroke(Retrok.ZERO + 1, Retrok.LSHIFT).code, keyboard.encode("!", Modifiers.NONE))
        assertEquals(KeyStroke(Retrok.SEMICOLON, Retrok.LSHIFT).code, keyboard.encode("[", Modifiers.NONE))
    }

    @Test
    fun keysArePositionalSoModifiersHeldChangeNothing() {
        val shifted = Modifiers(shift = true, ctrl = true, capsLock = true)
        assertEquals(Retrok.ZERO + 1, keyboard.encode("1", shifted))
        assertEquals(Retrok.A, keyboard.encode("A", shifted))
        assertEquals(Retrok.A, keyboard.encode("a", Modifiers.NONE))
    }

    @Test
    fun theC64sOwnKeysAreWhereTheCoreHasThem() {
        val expected = mapOf(
            "RUN_STOP" to Retrok.ESCAPE, "RESTORE" to Retrok.PAGEUP, "CBM" to Retrok.LCTRL, "CTRL" to Retrok.TAB,
            "CLR_HOME" to Retrok.HOME, "DEL" to Retrok.BACKSPACE, "SHIFT_LOCK" to Retrok.LSHIFT,
            "\\" to Retrok.INSERT, "^" to Retrok.DELETE, "_" to Retrok.BACKQUOTE,
            "@" to Retrok.LEFTBRACKET, "*" to Retrok.RIGHTBRACKET, ":" to Retrok.SEMICOLON, ";" to Retrok.QUOTE,
            "=" to Retrok.BACKSLASH, "+" to Retrok.MINUS, "-" to Retrok.EQUALS,
            "F1" to Retrok.F1, "F8" to Retrok.F1 + 7, "↑" to Retrok.UP, "←" to Retrok.LEFT
        )
        expected.forEach { (action, retrok) -> assertEquals(action, retrok, keyboard.encode(action, Modifiers.NONE)) }
    }

    @Test
    fun keysTheC64HasntGotSendNothing() {
        listOf("ESC", "TAB", "CAPS", "~", "{", "|", "`").forEach { action ->
            assertNull(action, keyboard.encode(action, Modifiers.NONE))
        }
        listOf("ESC", "TAB", "CAPS").forEach { assertTrue(it, !keyboard.has(it)) }
    }

    @Test
    fun everyCodeTheKernalTypesHasTheKeysThatTypeIt() {
        val tables = TestRoms.kernal
        val typing = TestRoms.keyboard.typing
        for (level in KeyLevel.entries) for (key in C64KeyMatrix.KEYS) {
            val code = tables.typed(key, level) ?: continue
            val (first, firstLevel) = tables.keyFor(code)!!
            val held = firstLevel.held?.let { keyboard.strokeFor(it)!!.key } ?: 0
            assertEquals("$key at $level", KeyStroke(keyboard.strokeFor(first)!!.key, held), typing.strokes[code])
        }
        assertEquals("RETURN", KeyStroke(Retrok.RETURN), typing.strokes[0x0D])
        assertEquals("SHIFT A", KeyStroke(Retrok.A, Retrok.LSHIFT), typing.strokes[0xC1])
        assertEquals("C= A", KeyStroke(Retrok.A, Retrok.LCTRL), typing.strokes[0xB0])
        // CTRL 1's black is no other key's (CTRL 2's white is CTRL E's too, first in the matrix).
        assertEquals("CTRL 1: black", KeyStroke(Retrok.ZERO + 1, Retrok.TAB), typing.strokes[0x90])
    }

    @Test
    fun aCodeNoKeyTypesHasNoKeys() {
        // $FF (π) is $DE's copy: the KERNAL types $DE with SHIFT ↑, never $FF.
        assertEquals(KeyStroke.NONE, TestRoms.keyboard.typing.strokes[0xFF])
    }

    @Test
    fun theStripsHoldOnlyKeysItHas() {
        for (letters in LetterLayout.entries) for (layer in StripLayer.entries) for (left in listOf(true, false)) {
            val strip = keyboard.keys.split(layer, left, letters)
            assertEquals(15, strip.size)
            strip.filter { it != NONE }.forEach { assertNotNull("$letters $layer $it", keyboard.encode(it, Modifiers.NONE)) }
        }
    }

    @Test
    fun splitNamesShiftAsTheFullKeyboardDoes() {
        // ⇧ would read as the C64's ↑ and CRSR↑, and SHIFT LOCK is too long for a cell.
        assertEquals("SHF", keyboard.keys.splitLabel("LSHIFT"))
        assertEquals("S/L", keyboard.keys.splitLabel("SHIFT_LOCK"))
        assertEquals("CRSR↑", keyboard.keys.splitLabel("↑"))
    }

    @Test
    fun aPhysicalKeyIsTheC64KeyInItsPlace() {
        assertEquals(PhysicalKeyResult.Key(Retrok.A), keyboard.physical(KeyEvent.KEYCODE_A, 'a'.code, false, false))
        assertEquals(PhysicalKeyResult.Key(Retrok.SEMICOLON), keyboard.physical(KeyEvent.KEYCODE_SEMICOLON, ':'.code, false, false))
        assertEquals(PhysicalKeyResult.Key(Retrok.LSHIFT), keyboard.physical(KeyEvent.KEYCODE_SHIFT_LEFT, 0, false, false))
        assertEquals(PhysicalKeyResult.Key(Retrok.LCTRL), keyboard.physical(KeyEvent.KEYCODE_CTRL_LEFT, 0, true, false))
        assertEquals(PhysicalKeyResult.Key(Retrok.F1 + 7), keyboard.physical(KeyEvent.KEYCODE_F8, 0, false, false))
        assertEquals("Caps Lock is the latch SHIFT LOCK is", PhysicalKeyResult.Lock("SHIFT_LOCK"), keyboard.physical(KeyEvent.KEYCODE_CAPS_LOCK, 0, false, false))
        assertEquals(PhysicalKeyResult.PassThrough, keyboard.physical(KeyEvent.KEYCODE_BACK, 0, false, false))
        assertEquals(PhysicalKeyResult.PassThrough, keyboard.physical(KeyEvent.KEYCODE_VOLUME_UP, 0, false, false))
    }

    @Test
    fun theKeyboardsNamesAreItsOwn() {
        assertEquals("RUN/STOP", keyboard.keys.name("RUN_STOP"))
        assertEquals("£", keyboard.keys.name("\\"))
        assertEquals("CRSR↓", keyboard.keys.name("↓"))
        assertEquals("C64", keyboard.id)
    }
}
