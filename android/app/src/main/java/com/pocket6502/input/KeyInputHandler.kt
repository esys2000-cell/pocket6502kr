package com.pocket6502.input

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pocket6502.core.Engine
import com.pocket6502.core.KeyboardPort
import java.util.concurrent.atomic.AtomicLong

object PhysicalKeyTokens {
    private val nextToken = AtomicLong(1L)

    fun next(): Long = nextToken.getAndUpdate { current ->
        if (current == Long.MAX_VALUE) 1L else current + 1L
    }
}

/**
 * Who holds each of two buttons (fire buttons 0 / 1, or the machine buttons):
 * one is down while anyone holds it. [send] gets the mask when it changes.
 */
private class HeldButtons(private val send: (Int) -> Unit) {
    private val owners = mutableMapOf<Int, MutableSet<String>>()
    private var mask = 0

    fun update(affectedMask: Int, source: String, pressed: Boolean) {
        for (button in 0..1) {
            if (affectedMask and (1 shl button) == 0) continue
            val holders = owners.getOrPut(button) { mutableSetOf() }
            if (pressed) holders += source else holders -= source
        }
        val next = (0..1).fold(0) { m, button ->
            if (owners[button].isNullOrEmpty()) m else m or (1 shl button)
        }
        if (next != mask) {
            mask = next
            send(next)
        }
    }

    /** Forget every holder; the engine was already told to let go. */
    fun clear() {
        owners.clear()
        mask = 0
    }
}

class KeyInputHandler(
    private val engine: Engine,
    private val keyboard: () -> KeyboardLayout,
    /**
     * Called once for each touch press that should buzz: an on-screen key, a
     * new D-pad direction, a fire button, or the touch joystick leaving its
     * dead zone. Never for a physical keyboard.
     */
    private val touchHaptic: () -> Unit = {}
) {
    val heldModifierTokens = mutableStateMapOf<Long, String>()
    var capsLockActive: Boolean by mutableStateOf(true)
        private set

    /**
     * Letters go to the machine as capitals: always on a keyboard without lower case
     * (an Apple II / II+), otherwise while CAPS LOCK is on. A WORDS command follows
     * this, as typing would, and the WORDS bar shows the line in that case before it's
     * sent. (The paste dialog has its own UPPERCASE box.)
     */
    val typesCapitals: Boolean
        get() = !keyboard().hasLowerCase || capsLockActive

    /** This machine's keyboard has [action] (TAB, CAPS, ↑ … aren't on the II). */
    fun isSupported(action: String): Boolean = keyboard().has(action)

    /**
     * Goes up by one on every [cancelAll]. Touch controls use it as a
     * pointerInput key, so a gesture in progress is dropped when input is
     * cancelled (e.g. the app goes to the background).
     */
    var cancellationEpoch: Int by mutableStateOf(0)
        private set

    /** The running engine's keyboard: asked each time, as the engine changes with the model. */
    private val engineKeys: KeyboardPort? get() = engine.capabilities.keyboard

    private val fireButtons = HeldButtons { engine.capabilities.analogueJoystick?.setButtons(it) }
    private val machineButtons = HeldButtons { engine.capabilities.machineButtons?.set(it) }

    /**
     * Who is holding the joystick, newest last. The newest holder's position
     * is sent; when it lets go, the next one takes over, so a touch joystick
     * and (later) a controller stick don't fight.
     */
    private val paddleAxesOwners = LinkedHashMap<String, Pair<Float, Float>>()

    /** Physical keyboard keys held down: Android key code → what it pressed. */
    private val physicalKeysDown = mutableMapOf<Int, PhysicalPress>()

    private sealed interface PhysicalPress {
        data class Key(val token: Long) : PhysicalPress
        data class MachineButton(val button: Int) : PhysicalPress
        data object Swallowed : PhysicalPress
    }

    val ctrlActive: Boolean
        get() = heldModifierTokens.values.any { it == "CTRL" }

    val activeShiftKeys: Set<String>
        get() = heldModifierTokens.values
            .filterTo(mutableSetOf()) { it == "LSHIFT" || it == "RSHIFT" }

    val activeKeyboardActions: Set<String>
        get() = buildSet {
            if (ctrlActive) add("CTRL")
            addAll(activeShiftKeys)
            if (capsLockActive) add("CAPS")
        }

    /** [haptic]: buzz as a touch key does; false for a controller. */
    fun pressKey(pressToken: Long, keyDef: KeyDef, haptic: Boolean = true) {
        val layout = keyboard()
        val action = keyDef.action
        if (!layout.has(action)) return
        val metadata = KeyActionRegistry.metadata(action) ?: return
        if (haptic && metadata.behavior != KeyActionBehavior.NONE) touchHaptic()
        when (metadata.behavior) {
            KeyActionBehavior.NONE -> return
            KeyActionBehavior.TOGGLE_MODIFIER -> {
                capsLockActive = !capsLockActive
                engineKeys?.setCapsLock(capsLockActive)
                return
            }
            KeyActionBehavior.MACHINE_BUTTON -> {
                val button = requireNotNull(metadata.machineButton)
                machineButtons.update(1 shl button, "key:$pressToken", true)
                return
            }
            KeyActionBehavior.MOMENTARY_MODIFIER,
            KeyActionBehavior.REPEAT,
            KeyActionBehavior.CHARACTER,
            KeyActionBehavior.KEY -> Unit
        }
        val modifiers = Modifiers(shift = activeShiftKeys.isNotEmpty(), ctrl = ctrlActive, capsLock = capsLockActive)
        val code = layout.encode(action, modifiers) ?: return
        if (metadata.behavior == KeyActionBehavior.MOMENTARY_MODIFIER) heldModifierTokens[pressToken] = action
        engineKeys?.keyDown(pressToken, code)
    }

    fun releaseKey(pressToken: Long, keyDef: KeyDef) {
        val metadata = KeyActionRegistry.metadata(keyDef.action) ?: return
        when (metadata.behavior) {
            KeyActionBehavior.MOMENTARY_MODIFIER -> {
                heldModifierTokens.remove(pressToken)
                engineKeys?.keyUp(pressToken)
                return
            }
            KeyActionBehavior.TOGGLE_MODIFIER, KeyActionBehavior.NONE -> return
            KeyActionBehavior.MACHINE_BUTTON -> {
                val button = requireNotNull(metadata.machineButton)
                machineButtons.update(1 shl button, "key:$pressToken", false)
                return
            }
            KeyActionBehavior.CHARACTER,
            KeyActionBehavior.KEY,
            KeyActionBehavior.REPEAT -> Unit
        }
        engineKeys?.keyUp(pressToken)
    }

    /** A fire button (touch B0, B1, B0+B1, or a controller's) is pressed or let go. */
    fun setPaddleButtonMaskSource(
        affectedMask: Int,
        source: String,
        pressed: Boolean,
        haptic: Boolean = true
    ) {
        if (pressed && haptic) touchHaptic()
        fireButtons.update(affectedMask, source, pressed)
    }

    /**
     * [source] (e.g. a touch joystick's control ID) moves the joystick to
     * [x], [y] in -1..1. The newest holder wins. Buzzes once when the stick
     * leaves the centre (its dead zone already reads as exactly 0, 0).
     */
    fun setPaddleAxesSource(source: String, x: Float, y: Float, haptic: Boolean = true) {
        val previous = paddleAxesOwners.remove(source)
        val wasCentred = previous == null || (previous.first == 0f && previous.second == 0f)
        if (haptic && wasCentred && (x != 0f || y != 0f)) touchHaptic()
        paddleAxesOwners[source] = x to y
        engine.capabilities.analogueJoystick?.setAxes(x, y)
    }

    /** [source] lets go: the previous holder takes over, or the stick centres. */
    fun releasePaddleAxesSource(source: String) {
        if (paddleAxesOwners.remove(source) == null) return
        val (x, y) = paddleAxesOwners.values.lastOrNull() ?: (0f to 0f)
        engine.capabilities.analogueJoystick?.setAxes(x, y)
    }

    /**
     * A physical keyboard key went down. Returns true if the emulator took
     * it, false if Android should handle it (Back, volume, …). Repeats
     * while held are taken but ignored; the emulator repeats keys itself.
     */
    fun physicalKeyDown(keyCode: Int, typedChar: Int, ctrl: Boolean, isRepeat: Boolean): Boolean {
        if (keyCode in physicalKeysDown) return true
        if (isRepeat) return false
        val result = keyboard().physical(keyCode, typedChar, ctrl, capsLockActive)
        physicalKeysDown[keyCode] = when (result) {
            PhysicalKeyResult.PassThrough -> return false
            PhysicalKeyResult.Swallow -> PhysicalPress.Swallowed
            is PhysicalKeyResult.MachineButton -> {
                machineButtons.update(1 shl result.button, "keyboard:$keyCode", true)
                PhysicalPress.MachineButton(result.button)
            }
            is PhysicalKeyResult.Key -> {
                val token = PhysicalKeyTokens.next()
                engineKeys?.keyDown(token, result.code)
                PhysicalPress.Key(token)
            }
        }
        return true
    }

    /** A physical key came up. Returns true if its press went to the emulator. */
    fun physicalKeyUp(keyCode: Int): Boolean {
        when (val press = physicalKeysDown.remove(keyCode) ?: return false) {
            is PhysicalPress.Key -> engineKeys?.keyUp(press.token)
            is PhysicalPress.MachineButton ->
                machineButtons.update(1 shl press.button, "keyboard:$keyCode", false)
            PhysicalPress.Swallowed -> Unit
        }
        return true
    }

    fun cancelAll() {
        heldModifierTokens.keys.forEach { token ->
            engineKeys?.keyUp(token)
        }
        heldModifierTokens.clear()
        // Keys still physically down stay "taken" so their key-up doesn't
        // leak to Android, but they no longer press anything.
        physicalKeysDown.replaceAll { _, _ -> PhysicalPress.Swallowed }
        fireButtons.clear()
        machineButtons.clear()
        paddleAxesOwners.clear()
        engine.releaseAllInput()
        cancellationEpoch += 1
    }
}
