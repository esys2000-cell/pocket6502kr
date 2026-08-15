package com.pocket6502.input

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pocket6502.core.EmulatorBridge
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
    private val keyboardFamily: () -> AppleKeyboardFamily
) {
    val heldModifierTokens = mutableStateMapOf<Long, String>()
    var capsLockActive: Boolean by mutableStateOf(true)
        private set

    private val paddleButtonOwners = mutableMapOf<Int, MutableSet<String>>()
    private var paddleButtonMask = 0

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

    fun pressKey(pressToken: Long, keyDef: KeyDef) {
        val family = keyboardFamily()
        val metadata = KeyActionRegistry.metadata(keyDef.action) ?: return
        if (family !in metadata.supportedFamilies) return
        when (metadata.behavior) {
            KeyActionBehavior.NONE -> return
            KeyActionBehavior.MOMENTARY_MODIFIER -> {
                heldModifierTokens[pressToken] = keyDef.action
                EmulatorBridge.nativeKeyDown(pressToken, requireNotNull(metadata.nativeCode))
                return
            }
            KeyActionBehavior.TOGGLE_MODIFIER -> {
                capsLockActive = !capsLockActive
                EmulatorBridge.nativeSetCapsLock(capsLockActive)
                return
            }
            KeyActionBehavior.PADDLE_BUTTON -> {
                val button = requireNotNull(metadata.paddleButton)
                setPaddleButtonMaskSource(1 shl button, "key:$pressToken", true)
                return
            }
            KeyActionBehavior.REPEAT -> {
                EmulatorBridge.nativeKeyDown(pressToken, requireNotNull(metadata.nativeCode))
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
        EmulatorBridge.nativeKeyDown(pressToken, keyCode)
    }

    fun releaseKey(pressToken: Long, keyDef: KeyDef) {
        val metadata = KeyActionRegistry.metadata(keyDef.action) ?: return
        when (metadata.behavior) {
            KeyActionBehavior.MOMENTARY_MODIFIER -> {
                heldModifierTokens.remove(pressToken)
                EmulatorBridge.nativeKeyUp(pressToken)
                return
            }
            KeyActionBehavior.TOGGLE_MODIFIER, KeyActionBehavior.NONE -> return
            KeyActionBehavior.PADDLE_BUTTON -> {
                val button = requireNotNull(metadata.paddleButton)
                setPaddleButtonMaskSource(1 shl button, "key:$pressToken", false)
                return
            }
            KeyActionBehavior.CHARACTER,
            KeyActionBehavior.KEY,
            KeyActionBehavior.REPEAT -> Unit
        }
        EmulatorBridge.nativeKeyUp(pressToken)
    }

    fun setPaddleButtonMaskSource(affectedMask: Int, source: String, pressed: Boolean) {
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
            EmulatorBridge.nativeSetPaddleButtons(nextMask)
        }
    }

    fun cancelAll() {
        heldModifierTokens.keys.forEach { token ->
            EmulatorBridge.nativeKeyUp(token)
        }
        heldModifierTokens.clear()
        paddleButtonOwners.clear()
        paddleButtonMask = 0
        EmulatorBridge.neutralizeCustomInput()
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
