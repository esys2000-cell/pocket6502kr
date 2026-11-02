package com.pocket6502.input

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pocket6502.core.EmulatorBridgeApi
import java.util.concurrent.atomic.AtomicLong

object PhysicalKeyTokens {
    private val nextToken = AtomicLong(1L)

    fun next(): Long = nextToken.getAndUpdate { current ->
        if (current == Long.MAX_VALUE) 1L else current + 1L
    }
}

object AppleKeyCodes {
    const val LEFT_ARROW = 0x08
    const val RIGHT_ARROW = 0x15
    const val UP_ARROW = 0x0B
    const val DOWN_ARROW = 0x0A
    const val SPACE = 0x20
    const val RETURN = 0x0D
    const val ESCAPE = 0x1B
    const val TAB = 0x09
    const val DELETE = 0x7F
    const val BACKSLASH = 0x5C
}

class KeyInputHandler(
    private val bridge: EmulatorBridgeApi,
    private val keyboardFamily: () -> AppleKeyboardFamily,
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
     * Letters go to the Apple as capitals: always on an Apple II / II+ (no lower case),
     * on a IIe while CAPS LOCK is on. A WORDS command follows this, as typing would, and
     * the WORDS bar shows the line in that case before it's sent. (The paste dialog has
     * its own UPPERCASE box.)
     */
    val typesCapitals: Boolean
        get() = keyboardFamily() == AppleKeyboardFamily.APPLE_II || capsLockActive

    /** This machine's keyboard has [action] (TAB, CAPS, ↑ … are IIe only). */
    fun isSupported(action: String): Boolean = KeyActionRegistry.isSupported(action, keyboardFamily())

    /**
     * Goes up by one on every [cancelAll]. Touch controls use it as a
     * pointerInput key, so a gesture in progress is dropped when input is
     * cancelled (e.g. the app goes to the background).
     */
    var cancellationEpoch: Int by mutableStateOf(0)
        private set

    private val paddleButtonOwners = mutableMapOf<Int, MutableSet<String>>()
    private var paddleButtonMask = 0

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
        data class Button(val button: Int) : PhysicalPress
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
        val family = keyboardFamily()
        val metadata = KeyActionRegistry.metadata(keyDef.action) ?: return
        if (family !in metadata.supportedFamilies) return
        if (haptic && metadata.behavior != KeyActionBehavior.NONE) touchHaptic()
        when (metadata.behavior) {
            KeyActionBehavior.NONE -> return
            KeyActionBehavior.MOMENTARY_MODIFIER -> {
                heldModifierTokens[pressToken] = keyDef.action
                bridge.nativeKeyDown(pressToken, requireNotNull(metadata.nativeCode))
                return
            }
            KeyActionBehavior.TOGGLE_MODIFIER -> {
                capsLockActive = !capsLockActive
                bridge.nativeSetCapsLock(capsLockActive)
                return
            }
            KeyActionBehavior.PADDLE_BUTTON -> {
                val button = requireNotNull(metadata.paddleButton)
                updatePaddleButtons(1 shl button, "key:$pressToken", true)
                return
            }
            KeyActionBehavior.REPEAT -> {
                bridge.nativeKeyDown(pressToken, requireNotNull(metadata.nativeCode))
                return
            }
            KeyActionBehavior.CHARACTER, KeyActionBehavior.KEY -> Unit
        }

        var keyCode = keyDefToAppleKey(keyDef)
        val shiftActive = heldModifierTokens.values.any { it == "LSHIFT" || it == "RSHIFT" }
        if (shiftActive) {
            keyCode = shiftedAppleKey(keyCode)
        } else if (
            family == AppleKeyboardFamily.APPLE_IIE &&
            !capsLockActive &&
            keyDef.action.length == 1 &&
            keyDef.action[0] in 'A'..'Z'
        ) {
            keyCode = keyDef.action[0].lowercaseChar().code
        }
        if (heldModifierTokens.values.any { it == "CTRL" }) {
            if (keyCode in 0x40..0x7F) {
                keyCode = keyCode and 0x1F
            }
        }
        bridge.nativeKeyDown(pressToken, keyCode)
    }

    fun releaseKey(pressToken: Long, keyDef: KeyDef) {
        val metadata = KeyActionRegistry.metadata(keyDef.action) ?: return
        when (metadata.behavior) {
            KeyActionBehavior.MOMENTARY_MODIFIER -> {
                heldModifierTokens.remove(pressToken)
                bridge.nativeKeyUp(pressToken)
                return
            }
            KeyActionBehavior.TOGGLE_MODIFIER, KeyActionBehavior.NONE -> return
            KeyActionBehavior.PADDLE_BUTTON -> {
                val button = requireNotNull(metadata.paddleButton)
                updatePaddleButtons(1 shl button, "key:$pressToken", false)
                return
            }
            KeyActionBehavior.CHARACTER,
            KeyActionBehavior.KEY,
            KeyActionBehavior.REPEAT -> Unit
        }
        bridge.nativeKeyUp(pressToken)
    }

    /** A fire button (touch B0, B1, B0+B1, or a controller's) is pressed or let go. */
    fun setPaddleButtonMaskSource(
        affectedMask: Int,
        source: String,
        pressed: Boolean,
        haptic: Boolean = true
    ) {
        if (pressed && haptic) touchHaptic()
        updatePaddleButtons(affectedMask, source, pressed)
    }

    private fun updatePaddleButtons(affectedMask: Int, source: String, pressed: Boolean) {
        for (button in 0..1) {
            if (affectedMask and (1 shl button) == 0) continue
            val owners = paddleButtonOwners.getOrPut(button) { mutableSetOf() }
            if (pressed) owners += source else owners -= source
        }
        val nextMask = (0..1).fold(0) { mask, button ->
            if (paddleButtonOwners[button].isNullOrEmpty()) mask
            else mask or (1 shl button)
        }
        if (nextMask != paddleButtonMask) {
            paddleButtonMask = nextMask
            bridge.nativeSetPaddleButtons(nextMask)
        }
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
        bridge.nativeSetPaddleAxes(x, y)
    }

    /** [source] lets go: the previous holder takes over, or the stick centres. */
    fun releasePaddleAxesSource(source: String) {
        if (paddleAxesOwners.remove(source) == null) return
        val (x, y) = paddleAxesOwners.values.lastOrNull() ?: (0f to 0f)
        bridge.nativeSetPaddleAxes(x, y)
    }

    /**
     * A physical keyboard key went down. Returns true if the emulator took
     * it, false if Android should handle it (Back, volume, …). Repeats
     * while held are taken but ignored; the emulator repeats keys itself.
     */
    fun physicalKeyDown(keyCode: Int, typedChar: Int, ctrl: Boolean, isRepeat: Boolean): Boolean {
        if (keyCode in physicalKeysDown) return true
        if (isRepeat) return false
        val result = PhysicalKeyMap.map(
            keyCode, typedChar, ctrl, keyboardFamily(), capsLockActive
        )
        physicalKeysDown[keyCode] = when (result) {
            PhysicalKeyResult.PassThrough -> return false
            PhysicalKeyResult.Swallow -> PhysicalPress.Swallowed
            is PhysicalKeyResult.Button -> {
                updatePaddleButtons(1 shl result.button, "keyboard:$keyCode", true)
                PhysicalPress.Button(result.button)
            }
            is PhysicalKeyResult.Key -> {
                val token = PhysicalKeyTokens.next()
                bridge.nativeKeyDown(token, result.appleCode)
                PhysicalPress.Key(token)
            }
        }
        return true
    }

    /** A physical key came up. Returns true if its press went to the emulator. */
    fun physicalKeyUp(keyCode: Int): Boolean {
        when (val press = physicalKeysDown.remove(keyCode) ?: return false) {
            is PhysicalPress.Key -> bridge.nativeKeyUp(press.token)
            is PhysicalPress.Button ->
                updatePaddleButtons(1 shl press.button, "keyboard:$keyCode", false)
            PhysicalPress.Swallowed -> Unit
        }
        return true
    }

    fun cancelAll() {
        heldModifierTokens.keys.forEach { token ->
            bridge.nativeKeyUp(token)
        }
        heldModifierTokens.clear()
        // Keys still physically down stay "taken" so their key-up doesn't
        // leak to Android, but they no longer press anything.
        physicalKeysDown.replaceAll { _, _ -> PhysicalPress.Swallowed }
        paddleButtonOwners.clear()
        paddleButtonMask = 0
        paddleAxesOwners.clear()
        bridge.neutralizeCustomInput()
        cancellationEpoch += 1
    }

    companion object {
        fun keyDefToAppleKey(keyDef: KeyDef): Int = when (keyDef.action) {
            "←" -> AppleKeyCodes.LEFT_ARROW
            "→" -> AppleKeyCodes.RIGHT_ARROW
            "↑" -> AppleKeyCodes.UP_ARROW
            "↓" -> AppleKeyCodes.DOWN_ARROW
            "SPC" -> AppleKeyCodes.SPACE
            "RET" -> AppleKeyCodes.RETURN
            "ESC" -> AppleKeyCodes.ESCAPE
            "TAB" -> AppleKeyCodes.TAB
            "DEL" -> AppleKeyCodes.DELETE
            "\\" -> AppleKeyCodes.BACKSLASH
            else -> {
                if (keyDef.action.length == 1) keyDef.action[0].code
                else AppleKeyCodes.SPACE
            }
        }

        fun shiftedAppleKey(keyCode: Int): Int = when (keyCode.toChar()) {
            '1' -> '!'.code
            '2' -> '@'.code
            '3' -> '#'.code
            '4' -> '$'.code
            '5' -> '%'.code
            '6' -> '^'.code
            '7' -> '&'.code
            '8' -> '*'.code
            '9' -> '('.code
            '0' -> ')'.code
            '-' -> '_'.code
            '=' -> '+'.code
            ',' -> '<'.code
            '.' -> '>'.code
            '/' -> '?'.code
            ';' -> ':'.code
            '[' -> '{'.code
            ']' -> '}'.code
            '\'' -> '"'.code
            '\\' -> '|'.code
            '`' -> '~'.code
            else -> keyCode
        }
    }
}
