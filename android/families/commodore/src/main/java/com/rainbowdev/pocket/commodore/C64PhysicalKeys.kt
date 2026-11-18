package com.rainbowdev.pocket.commodore

import android.view.KeyEvent
import com.rainbowdev.pocket.core.PhysicalKeyResult

/**
 * A key on a physical (USB or Bluetooth) keyboard as a C64 key, by where it
 * is, not what it types: the core's positional keymap places the C64's keys
 * on a PC keyboard (`retrodep/arch_keymap.c`), so `;` is the C64's `:`,
 * Tab is CTRL, Left Ctrl is C=, Esc is RUN/STOP and Page Up is RESTORE.
 * SHIFT and Ctrl are keys of their own here; Caps Lock is SHIFT LOCK. Anything else
 * (Back, volume) is Android's.
 */
internal object C64PhysicalKeys {
    fun map(keyCode: Int): PhysicalKeyResult = when (keyCode) {
        // The on-screen SHIFT LOCK's latch: one key, however it's pressed.
        KeyEvent.KEYCODE_CAPS_LOCK -> PhysicalKeyResult.Lock("SHIFT_LOCK")
        else -> RETROK[keyCode]?.let(PhysicalKeyResult::Key) ?: PhysicalKeyResult.PassThrough
    }

    private val RETROK: Map<Int, Int> =
        (0..25).associate { KeyEvent.KEYCODE_A + it to Retrok.A + it } +
            (0..9).associate { KeyEvent.KEYCODE_0 + it to Retrok.ZERO + it } +
            (0..7).associate { KeyEvent.KEYCODE_F1 + it to Retrok.F1 + it } +
            mapOf(
                KeyEvent.KEYCODE_GRAVE to Retrok.BACKQUOTE,
                KeyEvent.KEYCODE_MINUS to Retrok.MINUS,
                KeyEvent.KEYCODE_EQUALS to Retrok.EQUALS,
                KeyEvent.KEYCODE_INSERT to Retrok.INSERT,
                KeyEvent.KEYCODE_MOVE_HOME to Retrok.HOME,
                KeyEvent.KEYCODE_DEL to Retrok.BACKSPACE,
                KeyEvent.KEYCODE_TAB to Retrok.TAB,
                KeyEvent.KEYCODE_LEFT_BRACKET to Retrok.LEFTBRACKET,
                KeyEvent.KEYCODE_RIGHT_BRACKET to Retrok.RIGHTBRACKET,
                KeyEvent.KEYCODE_FORWARD_DEL to Retrok.DELETE,
                KeyEvent.KEYCODE_PAGE_UP to Retrok.PAGEUP,
                KeyEvent.KEYCODE_ESCAPE to Retrok.ESCAPE,
                KeyEvent.KEYCODE_SEMICOLON to Retrok.SEMICOLON,
                KeyEvent.KEYCODE_APOSTROPHE to Retrok.QUOTE,
                KeyEvent.KEYCODE_BACKSLASH to Retrok.BACKSLASH,
                KeyEvent.KEYCODE_ENTER to Retrok.RETURN,
                KeyEvent.KEYCODE_NUMPAD_ENTER to Retrok.RETURN,
                KeyEvent.KEYCODE_CTRL_LEFT to Retrok.LCTRL,
                KeyEvent.KEYCODE_SHIFT_LEFT to Retrok.LSHIFT,
                KeyEvent.KEYCODE_SHIFT_RIGHT to Retrok.RSHIFT,
                KeyEvent.KEYCODE_COMMA to Retrok.COMMA,
                KeyEvent.KEYCODE_PERIOD to Retrok.PERIOD,
                KeyEvent.KEYCODE_SLASH to Retrok.SLASH,
                KeyEvent.KEYCODE_SPACE to Retrok.SPACE,
                KeyEvent.KEYCODE_DPAD_UP to Retrok.UP,
                KeyEvent.KEYCODE_DPAD_DOWN to Retrok.DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT to Retrok.LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT to Retrok.RIGHT
            )
}
