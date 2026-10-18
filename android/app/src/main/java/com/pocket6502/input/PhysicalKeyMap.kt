package com.pocket6502.input

import android.view.KeyEvent

/** What a physical keyboard key does in the emulator. */
sealed interface PhysicalKeyResult {
    /** Press this Apple key code. */
    data class Key(val appleCode: Int) : PhysicalKeyResult

    /** Hold Apple fire button 0 (Open Apple) or 1 (Solid Apple). */
    data class Button(val button: Int) : PhysicalKeyResult

    /** An Apple key this model doesn't have: swallow it, do nothing. */
    data object Swallow : PhysicalKeyResult

    /** Not for the Apple II (Back, volume, Caps Lock …): let Android handle it. */
    data object PassThrough : PhysicalKeyResult
}

/**
 * Turns a key on a physical (USB or Bluetooth) keyboard into an Apple II key.
 * Plain function of its inputs so it can be unit tested.
 *
 * - Ordinary keys send the character the keyboard types, so `@`, `"` etc.
 *   come out right on any layout.
 * - Letters: always capitals on the Apple II (it has no lower case). On the
 *   IIe they follow the Apple's CAPS, same as the on-screen keyboard: CAPS on
 *   gives capitals, CAPS off gives what you type (Shift for capitals).
 * - Ctrl + key sends the control code, e.g. Ctrl+S → ^S.
 * - Backspace is ← (as in AppleWin); Forward Delete is the IIe's DELETE.
 * - Left Alt is Open Apple, Right Alt is Solid Apple (IIe only).
 */
object PhysicalKeyMap {

    /**
     * @param keyCode the Android key code ([KeyEvent.KEYCODE_A] …)
     * @param typedChar the character the key types with Shift applied but
     *   without Ctrl or Alt, or 0 if it types nothing
     * @param ctrl a Ctrl key is held
     */
    fun map(
        keyCode: Int,
        typedChar: Int,
        ctrl: Boolean,
        family: AppleKeyboardFamily,
        capsLockActive: Boolean
    ): PhysicalKeyResult {
        val iie = family == AppleKeyboardFamily.APPLE_IIE
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> return PhysicalKeyResult.Key(AppleKeyCodes.LEFT_ARROW)
            KeyEvent.KEYCODE_DPAD_RIGHT -> return PhysicalKeyResult.Key(AppleKeyCodes.RIGHT_ARROW)
            KeyEvent.KEYCODE_DPAD_UP -> return iieOnly(iie, AppleKeyCodes.UP_ARROW)
            KeyEvent.KEYCODE_DPAD_DOWN -> return iieOnly(iie, AppleKeyCodes.DOWN_ARROW)
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER -> return PhysicalKeyResult.Key(AppleKeyCodes.RETURN)
            KeyEvent.KEYCODE_ESCAPE -> return PhysicalKeyResult.Key(AppleKeyCodes.ESCAPE)
            KeyEvent.KEYCODE_TAB -> return PhysicalKeyResult.Key(AppleKeyCodes.TAB)
            KeyEvent.KEYCODE_SPACE -> return PhysicalKeyResult.Key(AppleKeyCodes.SPACE)
            KeyEvent.KEYCODE_DEL -> return PhysicalKeyResult.Key(AppleKeyCodes.LEFT_ARROW)
            KeyEvent.KEYCODE_FORWARD_DEL -> return iieOnly(iie, AppleKeyCodes.DELETE)
            KeyEvent.KEYCODE_ALT_LEFT ->
                return if (iie) PhysicalKeyResult.Button(0) else PhysicalKeyResult.Swallow
            KeyEvent.KEYCODE_ALT_RIGHT ->
                return if (iie) PhysicalKeyResult.Button(1) else PhysicalKeyResult.Swallow
        }

        if (typedChar !in 0x20..0x7E) return PhysicalKeyResult.PassThrough
        var code = typedChar
        if (code in 'a'.code..'z'.code && (!iie || capsLockActive)) {
            code -= 0x20
        }
        if (ctrl) {
            if (code !in 0x40..0x7F) return PhysicalKeyResult.Swallow
            code = code and 0x1F
        }
        return PhysicalKeyResult.Key(code)
    }

    private fun iieOnly(iie: Boolean, appleCode: Int): PhysicalKeyResult =
        if (iie) PhysicalKeyResult.Key(appleCode) else PhysicalKeyResult.Swallow
}
