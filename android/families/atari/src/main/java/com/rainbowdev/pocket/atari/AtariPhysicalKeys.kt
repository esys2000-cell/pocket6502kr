package com.rainbowdev.pocket.atari

import android.view.KeyEvent
import com.rainbowdev.pocket.core.PhysicalKeyResult

/**
 * A key on a physical (USB or Bluetooth) keyboard as an Atari key, by where
 * it is, not what it types: the Atari's `<` `>` sit where a PC has `-` `=`,
 * its `-` `=` where a PC has `[` `]`, its `+` `*` where a PC has `'` `\`, and
 * the Atari key (INVERSE) where a PC has `` ` ``. F2 to F6 are OPTION,
 * SELECT, START, RESET and HELP, as the core has them; Pause is BREAK.
 * The arrows are the core's cursor keys (CTRL and `-` `=` `+` `*`). Anything
 * else (Back, volume) is Android's.
 */
internal object AtariPhysicalKeys {
    fun map(keyCode: Int): PhysicalKeyResult = RETROK[keyCode]?.let(PhysicalKeyResult::Key) ?: PhysicalKeyResult.PassThrough

    private val RETROK: Map<Int, Int> =
        (0..25).associate { KeyEvent.KEYCODE_A + it to Retrok.A + it } +
            (0..9).associate { KeyEvent.KEYCODE_0 + it to Retrok.ZERO + it } +
            mapOf(
                KeyEvent.KEYCODE_MINUS to Retrok.LESS,
                KeyEvent.KEYCODE_EQUALS to Retrok.GREATER,
                KeyEvent.KEYCODE_LEFT_BRACKET to Retrok.MINUS,
                KeyEvent.KEYCODE_RIGHT_BRACKET to Retrok.EQUALS,
                KeyEvent.KEYCODE_APOSTROPHE to Retrok.PLUS,
                KeyEvent.KEYCODE_BACKSLASH to Retrok.ASTERISK,
                KeyEvent.KEYCODE_SEMICOLON to Retrok.SEMICOLON,
                KeyEvent.KEYCODE_COMMA to Retrok.COMMA,
                KeyEvent.KEYCODE_PERIOD to Retrok.PERIOD,
                KeyEvent.KEYCODE_SLASH to Retrok.SLASH,
                KeyEvent.KEYCODE_SPACE to Retrok.SPACE,
                KeyEvent.KEYCODE_GRAVE to Retrok.BACKQUOTE,
                KeyEvent.KEYCODE_DEL to Retrok.BACKSPACE,
                KeyEvent.KEYCODE_TAB to Retrok.TAB,
                KeyEvent.KEYCODE_ESCAPE to Retrok.ESCAPE,
                KeyEvent.KEYCODE_ENTER to Retrok.RETURN,
                KeyEvent.KEYCODE_NUMPAD_ENTER to Retrok.RETURN,
                KeyEvent.KEYCODE_CAPS_LOCK to Retrok.CAPSLOCK,
                KeyEvent.KEYCODE_SHIFT_LEFT to Retrok.LSHIFT,
                KeyEvent.KEYCODE_SHIFT_RIGHT to Retrok.RSHIFT,
                KeyEvent.KEYCODE_CTRL_LEFT to Retrok.LCTRL,
                KeyEvent.KEYCODE_CTRL_RIGHT to Retrok.RCTRL,
                KeyEvent.KEYCODE_F2 to Retrok.F2,
                KeyEvent.KEYCODE_F3 to Retrok.F3,
                KeyEvent.KEYCODE_F4 to Retrok.F4,
                KeyEvent.KEYCODE_F5 to Retrok.F5,
                KeyEvent.KEYCODE_F6 to Retrok.F6,
                KeyEvent.KEYCODE_BREAK to Retrok.PAUSE,
                KeyEvent.KEYCODE_DPAD_UP to Retrok.UP,
                KeyEvent.KEYCODE_DPAD_DOWN to Retrok.DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT to Retrok.LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT to Retrok.RIGHT
            )
}
