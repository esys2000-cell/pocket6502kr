package com.pocket6502.apple.input

import android.view.KeyEvent
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.PhysicalKeyResult
import com.rainbowdev.pocket.core.has

/**
 * Turns a key on a physical (USB or Bluetooth) keyboard into an Apple II key:
 * [AppleKeyboardFamily.physical]. Plain function of its inputs so it can be unit tested.
 *
 * - Ordinary keys send the character the keyboard types, so `@`, `"` etc.
 *   come out right on any layout.
 * - Letters: always capitals on the Apple II (it has no lower case). On the
 *   IIe they follow the Apple's CAPS, same as the on-screen keyboard: CAPS on
 *   gives capitals, CAPS off gives what you type (Shift for capitals).
 * - Ctrl + key sends the control code, e.g. Ctrl+S → ^S.
 * - Backspace is ← (as in AppleWin); Forward Delete is the IIe's DELETE.
 * - Left Alt is Open Apple, Right Alt is Solid Apple (IIe and IIgs; the
 *   IIgs's Command and Option). A key the family's keyboard lacks
 *   ([AppleKeyboardFamily.has]) is swallowed.
 * - Ctrl + Print Screen is CTRL + RESET; Print Screen alone is left to Android.
 */
object ApplePhysicalKeys {

    /** As [KeyboardLayout.physical], for [family]. */
    fun map(
        keyCode: Int,
        typedChar: Int,
        ctrl: Boolean,
        family: AppleKeyboardFamily,
        capsLockActive: Boolean
    ): PhysicalKeyResult {
        // Keys this family's keyboard lacks are swallowed, as on screen.
        fun ifHas(action: String, result: PhysicalKeyResult) =
            if (family.has(action)) result else PhysicalKeyResult.Swallow
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> return PhysicalKeyResult.Key(AppleKeyCodes.LEFT_ARROW)
            KeyEvent.KEYCODE_DPAD_RIGHT -> return PhysicalKeyResult.Key(AppleKeyCodes.RIGHT_ARROW)
            KeyEvent.KEYCODE_DPAD_UP -> return ifHas("↑", PhysicalKeyResult.Key(AppleKeyCodes.UP_ARROW))
            KeyEvent.KEYCODE_DPAD_DOWN -> return ifHas("↓", PhysicalKeyResult.Key(AppleKeyCodes.DOWN_ARROW))
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER -> return PhysicalKeyResult.Key(AppleKeyCodes.RETURN)
            KeyEvent.KEYCODE_ESCAPE -> return PhysicalKeyResult.Key(AppleKeyCodes.ESCAPE)
            KeyEvent.KEYCODE_TAB -> return PhysicalKeyResult.Key(AppleKeyCodes.TAB)
            KeyEvent.KEYCODE_SPACE -> return PhysicalKeyResult.Key(AppleKeyCodes.SPACE)
            KeyEvent.KEYCODE_DEL -> return PhysicalKeyResult.Key(AppleKeyCodes.LEFT_ARROW)
            KeyEvent.KEYCODE_FORWARD_DEL -> return ifHas("DEL", PhysicalKeyResult.Key(AppleKeyCodes.DELETE))
            KeyEvent.KEYCODE_ALT_LEFT -> return ifHas("OPEN_APPLE", PhysicalKeyResult.MachineButton(0))
            KeyEvent.KEYCODE_ALT_RIGHT -> return ifHas("SOLID_APPLE", PhysicalKeyResult.MachineButton(1))
            KeyEvent.KEYCODE_SYSRQ ->
                return if (ctrl) PhysicalKeyResult.Key(AppleKeyCodes.CTRL_RESET)
                else PhysicalKeyResult.PassThrough
        }

        if (typedChar !in 0x20..0x7E) return PhysicalKeyResult.PassThrough
        var code = typedChar
        if (code in 'a'.code..'z'.code && (!family.hasLowerCase || capsLockActive)) {
            code -= 0x20
        }
        if (ctrl) {
            code = AppleKeyCodes.withCtrl(code) ?: return PhysicalKeyResult.Swallow
        }
        return PhysicalKeyResult.Key(code)
    }
}
