package com.rainbowdev.pocket.input.split

import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.NONE
import com.rainbowdev.pocket.core.OrbKeyboard
import com.rainbowdev.pocket.core.StripLayer
import com.rainbowdev.pocket.input.FakeInputEngine
import com.rainbowdev.pocket.input.FakeInputEngine.Call
import com.rainbowdev.pocket.input.KeyInputHandler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitKeysTest {
    private val engine = FakeInputEngine()
    private var family = OrbKeyboard.FULL
    private val keys = KeyInputHandler(engine, { family })
    private val split = SplitKeys(keys)

    private fun tap(action: String) = split.press(action)()

    private fun downs() = engine.inputCalls.filterIsInstance<Call.KeyDown>().map { it.code }

    // --- Pressing --------------------------------------------------------------

    @Test
    fun aKeyIsDownWhileTouchedAndUpOnLift() {
        val letGo = split.press("A")
        assertEquals(listOf('A'.code), downs())
        assertTrue(engine.inputCalls.none { it is Call.KeyUp })
        letGo()
        assertEquals(1, engine.inputCalls.count { it is Call.KeyUp })
    }

    @Test
    fun ctrlTappedWaitsForTheNextKeyThenComesUp() {
        tap("CTRL")
        assertTrue(split.isDown("CTRL"))
        tap("C")
        assertEquals(listOf(0x103, 0x03), downs())     // CTRL down, then Ctrl-C
        assertFalse(split.isDown("CTRL"))
        assertEquals(2, engine.inputCalls.count { it is Call.KeyUp })
        tap("D")
        assertEquals("the next key is plain", 'D'.code, downs().last())
    }

    @Test
    fun ctrlHeldStaysDownForSeveralKeysUntilLetGo() {
        val letGoCtrl = split.press("CTRL")
        tap("C")
        tap("S")
        assertEquals(listOf(0x103, 0x03, 0x13), downs())
        assertTrue("still held", split.isDown("CTRL"))
        letGoCtrl()
        assertFalse(split.isDown("CTRL"))
    }

    @Test
    fun aWaitingKeyTappedAgainComesUp() {
        tap("CTRL")
        tap("CTRL")
        assertFalse(split.isDown("CTRL"))
        tap("C")
        assertEquals('C'.code, downs().last())
    }

    @Test
    fun shiftTypesOneCapitalWithCapsLockOff() {
        tap("CAPS")
        tap(SHIFT)
        tap("A")
        tap("B")
        assertEquals(listOf('A'.code, 'b'.code), downs().filter { it != 0x101 })
    }

    @Test
    fun aKeyHeldWhileTheLayerChangesIsStillLetGo() {
        val letGo = split.press("←")
        split.nextLayer()
        letGo()
        assertEquals(1, engine.inputCalls.count { it is Call.KeyUp })
    }

    @Test
    fun cancellingInputForgetsAWaitingKey() {
        tap("CTRL")
        keys.cancelAll()
        assertFalse(split.isDown("CTRL"))
        tap("C")
        assertEquals('C'.code, downs().last())
    }

    // --- Layers ----------------------------------------------------------------

    private fun everyKey(family: OrbKeyboard, letters: LetterLayout) = StripLayer.entries.flatMap { layer ->
        family.keys.split(layer, left = true, letters) + family.keys.split(layer, left = false, letters)
    }

    @Test
    fun everyLayerIsFifteenValidKeysAStrip() {
        for (f in OrbKeyboard.entries) for (letters in LetterLayout.entries) for (layer in StripLayer.entries) for (left in listOf(true, false)) {
            val keys = f.keys.split(layer, left, letters)
            assertEquals("$f $letters $layer", 15, keys.size)
            assertTrue("$f $letters $layer: $keys", keys.all { it == NONE || f.has(it) })
        }
    }

    @Test
    fun everyKeyOfTheIIeIsOnALayerOrTheBottomRow() {
        val bottom = listOf("←", "SPC", "RET")
        for (letters in LetterLayout.entries) {
            val all = everyKey(OrbKeyboard.FULL, letters) + bottom
            val missing = ('!'..'~').filter { !it.isLowerCase() && it.toString() !in all } +
                listOf("ESC", "TAB", "DEL", "CTRL", SHIFT, "CAPS", "ORB_A", "ORB_B", "↑", "↓", "←", "→")
                    .filter { it !in all }
            assertTrue("$letters missing: $missing", missing.isEmpty())
        }
    }

    @Test
    fun aToZEndsTheLettersWithTheKeysThatGoWithThem() {
        val full = OrbKeyboard.FULL
        val aToZ = LetterLayout.ALPHABET
        assertEquals(listOf("M", "CTRL", "ESC"), full.keys.split(StripLayer.LETTERS, left = true, aToZ).takeLast(3))
        assertEquals(listOf("Z", SHIFT, "CAPS"), full.keys.split(StripLayer.LETTERS, left = false, aToZ).takeLast(3))
        assertEquals(
            listOf("Z", "'", "REPT"),
            OrbKeyboard.SMALL.keys.split(StripLayer.LETTERS, left = false, aToZ).takeLast(3)
        )
    }

    @Test
    fun everyLetterLayoutHasTheKeysThatGoWithTheLetters() {
        for (letters in LetterLayout.entries) {
            val strips = OrbKeyboard.FULL.keys.let { it.split(StripLayer.LETTERS, true, letters) + it.split(StripLayer.LETTERS, false, letters) }
            assertEquals("$letters", listOf("CTRL", "ESC", SHIFT, "CAPS"), strips.filter { it.length > 1 })
        }
    }

    @Test
    fun theIIPlusHasRepeatAndNoIIeKeys() {
        val all = everyKey(OrbKeyboard.SMALL, LetterLayout.ALPHABET)
        assertTrue("REPT" in all)
        assertTrue("' stays on the letters", "'" in OrbKeyboard.SMALL.keys.split(StripLayer.LETTERS, left = false, LetterLayout.ALPHABET))
        for (iieOnly in listOf("TAB", "DEL", "CAPS", "ORB_A", "ORB_B", "↑", "↓", SHIFT)) {
            assertFalse(iieOnly, iieOnly in all)
        }
    }
}
