package com.rainbowdev.pocket.input.split

import com.pocket6502.input.AppleKeyboardFamily
import com.rainbowdev.pocket.core.NONE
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
    private var family = AppleKeyboardFamily.APPLE_IIE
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

    private fun everyKey(family: AppleKeyboardFamily) = StripLayer.entries.flatMap { layer ->
        family.keys.split(layer, left = true) + family.keys.split(layer, left = false)
    }

    @Test
    fun everyLayerIsFifteenValidKeysAStrip() {
        for (f in AppleKeyboardFamily.entries) for (layer in StripLayer.entries) for (left in listOf(true, false)) {
            val keys = f.keys.split(layer, left)
            assertEquals("$f $layer", 15, keys.size)
            assertTrue("$f $layer: $keys", keys.all { it == NONE || f.has(it) })
        }
    }

    @Test
    fun everyKeyOfTheIIeIsOnALayerOrTheBottomRow() {
        val bottom = listOf("←", "SPC", "RET")
        val all = everyKey(AppleKeyboardFamily.APPLE_IIE) + bottom
        val missing = ('!'..'~').filter { !it.isLowerCase() && it.toString() !in all } +
            listOf("ESC", "TAB", "DEL", "CTRL", SHIFT, "CAPS", "OPEN_APPLE", "SOLID_APPLE", "↑", "↓", "←", "→")
                .filter { it !in all }
        assertTrue("missing: $missing", missing.isEmpty())
    }

    @Test
    fun theLettersEndWithTheKeysThatGoWithThem() {
        val iie = AppleKeyboardFamily.APPLE_IIE
        assertEquals(listOf("M", "CTRL", "ESC"), iie.keys.split(StripLayer.LETTERS, left = true).takeLast(3))
        assertEquals(listOf("Z", SHIFT, "CAPS"), iie.keys.split(StripLayer.LETTERS, left = false).takeLast(3))
        assertEquals(
            listOf("Z", "'", "REPT"),
            AppleKeyboardFamily.APPLE_II.keys.split(StripLayer.LETTERS, left = false).takeLast(3)
        )
    }

    @Test
    fun theIIPlusHasRepeatAndNoIIeKeys() {
        val all = everyKey(AppleKeyboardFamily.APPLE_II)
        assertTrue("REPT" in all)
        assertTrue("' stays on the letters", "'" in AppleKeyboardFamily.APPLE_II.keys.split(StripLayer.LETTERS, left = false))
        for (iieOnly in listOf("TAB", "DEL", "CAPS", "OPEN_APPLE", "SOLID_APPLE", "↑", "↓", SHIFT)) {
            assertFalse(iieOnly, iieOnly in all)
        }
    }
}
