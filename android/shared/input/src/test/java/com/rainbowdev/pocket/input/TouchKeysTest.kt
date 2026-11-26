package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.KeyActionBehavior
import com.rainbowdev.pocket.core.KeyActionCategory
import com.rainbowdev.pocket.core.KeyActionMetadata
import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.core.KeyActions
import com.rainbowdev.pocket.core.KeyDef
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.Modifiers
import com.rainbowdev.pocket.core.OrbKeyboard
import com.rainbowdev.pocket.input.FakeInputEngine.Call
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The on-screen keyboards' keys (FULL's, SPLIT's): held, tapped to wait for the next, held to lock. */
class TouchKeysTest {
    private val engine = FakeInputEngine()
    private var family = OrbKeyboard.FULL
    private val keys = KeyInputHandler(engine, { family }, ticker = ManualTicker())
    private var buzzes = 0
    private val touch = TouchKeys(keys, buzz = { buzzes++ })

    private fun press(action: String) = touch.press(KeyDef(id = action, text = action, action = action))
    private fun tap(action: String) = press(action).letGo()

    /** Held the long-press time, then let go with nothing else pressed. */
    private fun holdAndLetGo(action: String) = press(action).run { held(); letGo() }

    private fun downs() = engine.inputCalls.filterIsInstance<Call.KeyDown>().map { it.code }
    private fun ups() = engine.inputCalls.count { it is Call.KeyUp }

    // --- Pressing --------------------------------------------------------------

    @Test
    fun aKeyIsDownWhileTouchedAndUpOnLift() {
        val key = press("A")
        assertEquals(listOf('A'.code), downs())
        assertEquals(0, ups())
        key.letGo()
        assertEquals(1, ups())
    }

    @Test
    fun ctrlTappedWaitsForTheNextKeyThenComesUp() {
        tap("CTRL")
        assertTrue(touch.isDown("CTRL"))
        assertFalse("waiting isn't locked", touch.isLocked("CTRL"))
        tap("C")
        assertEquals(listOf(0x103, 0x03), downs())     // CTRL down, then Ctrl-C
        assertFalse(touch.isDown("CTRL"))
        assertEquals(2, ups())
        tap("D")
        assertEquals("the next key is plain", 'D'.code, downs().last())
    }

    @Test
    fun ctrlHeldStaysDownForSeveralKeysUntilLetGo() {
        val ctrl = press("CTRL")
        tap("C")
        tap("S")
        assertEquals(listOf(0x103, 0x03, 0x13), downs())
        assertTrue("still held", touch.isDown("CTRL"))
        ctrl.letGo()
        assertFalse(touch.isDown("CTRL"))
    }

    @Test
    fun aWaitingKeyTappedAgainComesUp() {
        tap("CTRL")
        tap("CTRL")
        assertFalse(touch.isDown("CTRL"))
        tap("C")
        assertEquals('C'.code, downs().last())
    }

    @Test
    fun shiftTypesOneCapitalWithCapsLockOff() {
        tap("CAPS")
        tap("LSHIFT")
        tap("A")
        tap("B")
        assertEquals(listOf('A'.code, 'b'.code), downs().filter { it != 0x101 })
    }

    @Test
    fun aKeyIsLetGoOfWhereverItsCellHasGone() {
        val key = press("←")
        key.letGo()
        assertEquals(1, ups())
    }

    @Test
    fun cancellingInputForgetsAWaitingKey() {
        tap("CTRL")
        keys.cancelAll()
        assertFalse(touch.isDown("CTRL"))
        tap("C")
        assertEquals('C'.code, downs().last())
    }

    @Test
    fun aKeyCancelledUnderItsFingerDoesNothingWhenLifted() {
        val ctrl = press("CTRL")
        keys.cancelAll()
        ctrl.letGo()
        assertFalse("it doesn't wait", touch.isDown("CTRL"))
        tap("C")
        assertEquals('C'.code, downs().last())
    }

    // --- Locking ---------------------------------------------------------------

    @Test
    fun heldUntilItShowsLockedAndLetGoAloneItLocksForEveryKey() {
        val ctrl = press("CTRL")
        ctrl.held()
        assertTrue("shown locked before it's let go", touch.isLocked("CTRL"))
        assertEquals("it buzzes as it shows", 1, buzzes)
        ctrl.letGo()
        tap("C")
        tap("S")
        assertEquals(listOf(0x103, 0x03, 0x13), downs())
        assertTrue(touch.isLocked("CTRL"))
        assertEquals("CTRL stays down", 2, ups())
    }

    @Test
    fun aLockedKeyTappedComesUp() {
        holdAndLetGo("CTRL")
        engine.inputCalls.clear()
        tap("CTRL")
        assertEquals("CTRL comes up, and nothing else", listOf(Call.KeyUp::class), engine.inputCalls.map { it::class })
        assertFalse(touch.isDown("CTRL"))
        assertFalse(touch.isLocked("CTRL"))
        tap("C")
        assertEquals("plain again", 'C'.code, downs().last())
    }

    @Test
    fun heldLongWithAnotherKeyItsAHoldNotALock() {
        val shift = press("LSHIFT")
        shift.held()
        tap("A")
        assertFalse("another key: no lock coming", touch.isLocked("LSHIFT"))
        shift.letGo()
        assertFalse(touch.isDown("LSHIFT"))
        tap("1")
        assertEquals("1 unshifted (CAPS doesn't shift it)", '1'.code, downs().last())
    }

    @Test
    fun theIIsReptDoesntLock() {
        family = OrbKeyboard.SMALL
        val rept = press("REPT")
        rept.held()
        assertFalse(touch.isLocked("REPT"))
        assertEquals("nothing to buzz for", 0, buzzes)
        rept.letGo()
        assertTrue("it waits, as tapped", touch.isDown("REPT"))
    }

    @Test
    fun aLockingKeyShowsLockedAndHasALight() {
        family = OrbKeyboard.SMALL
        tap("SHIFT_LOCK")
        assertTrue(touch.isLocked("SHIFT_LOCK"))
        assertTrue(touch.hasLight("SHIFT_LOCK"))
        tap("SHIFT_LOCK")
        assertFalse(touch.isLocked("SHIFT_LOCK"))
    }

    @Test
    fun aKeyTheMachineLightsHasALightLitOnlyWhileTheMachineSaysAndIsPressedAsAKey() {
        val machineCaps = object : KeyboardLayout by OrbKeyboard.FULL {
            override val actions = KeyActions(
                KeyActionRegistry.SHARED.filter { it.action != "CAPS" } + KeyActionMetadata("CAPS", KeyActionCategory.SYSTEM, KeyActionBehavior.LitByMachine)
            )
            override fun encode(action: String, modifiers: Modifiers): Int? = if (action == "CAPS") MACHINE_CAPS else OrbKeyboard.FULL.encode(action, modifiers)
        }
        val engine = FakeInputEngine()
        val touch = TouchKeys(KeyInputHandler(engine, { machineCaps }, ticker = ManualTicker()), buzz = {})
        assertTrue("its key has a light, lit or not", touch.hasLight("CAPS"))
        assertFalse("the app's CAPS LOCK doesn't light it", touch.isLit("CAPS", machineLit = emptySet()))
        assertTrue("the machine does", touch.isLit("CAPS", machineLit = setOf("CAPS")))
        touch.press(KeyDef(id = "CAPS", text = "CAPS", action = "CAPS")).letGo()
        assertEquals("pressed, it's the machine's key", listOf(MACHINE_CAPS), engine.inputCalls.filterIsInstance<Call.KeyDown>().map { it.code })
    }

    @Test
    fun cancellingInputUnlocks() {
        holdAndLetGo("CTRL")
        keys.cancelAll()
        assertFalse(touch.isDown("CTRL"))
        assertFalse(touch.isLocked("CTRL"))
        tap("C")
        assertEquals('C'.code, downs().last())
    }

    @Test
    fun aNewMachineHasNothingLocked() {
        holdAndLetGo("CTRL")
        keys.machineStarted()
        assertFalse(touch.isLocked("CTRL"))
        assertFalse("not held at the new machine", keys.ctrlActive)
    }

    // --- The hint that it can lock ---------------------------------------------

    @Test
    fun aModifierTappedForKeyAfterKeyCouldLock() {
        tap("CTRL")
        assertFalse("once is one key's wait", touch.anyWaitsAgain)
        tap("C")
        tap("CTRL")
        assertTrue(touch.waitsAgain("CTRL"))
        assertTrue(touch.anyWaitsAgain)
        tap("S")
        assertFalse("only while it waits", touch.anyWaitsAgain)
    }

    @Test
    fun anotherModifierStartsTheCountAgain() {
        tap("CTRL")
        tap("C")
        tap("LSHIFT")
        assertFalse(touch.anyWaitsAgain)
    }

    private companion object {
        const val MACHINE_CAPS = 0x62
    }
}
