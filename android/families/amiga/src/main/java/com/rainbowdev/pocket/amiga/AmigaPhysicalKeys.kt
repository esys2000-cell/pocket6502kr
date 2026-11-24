package com.rainbowdev.pocket.amiga

import android.view.KeyEvent
import com.rainbowdev.pocket.core.PhysicalKeyResult

/**
 * A key on a physical (USB or Bluetooth) keyboard as an Amiga key, by where
 * it is: a PC's main block is the A500's (US), each key sent as itself and
 * read by PUAE's keymap (`libretro-mapper.h`): Insert is HELP, the Windows
 * keys and Page Up and Page Down are the Amiga keys, Home and End the
 * keypad's ( and ); Delete is DEL. Anything else (Back, volume) is Android's.
 */
internal object AmigaPhysicalKeys {
    fun map(keyCode: Int): PhysicalKeyResult = RETROK[keyCode]?.let(PhysicalKeyResult::Key) ?: PhysicalKeyResult.PassThrough

    private val RETROK: Map<Int, Int> =
        (0..25).associate { KeyEvent.KEYCODE_A + it to Retrok.A + it } +
            (0..9).associate { KeyEvent.KEYCODE_0 + it to Retrok.ZERO + it } +
            (0..9).associate { KeyEvent.KEYCODE_F1 + it to Retrok.F1 + it } +
            mapOf(
                KeyEvent.KEYCODE_GRAVE to '`'.code,
                KeyEvent.KEYCODE_MINUS to '-'.code,
                KeyEvent.KEYCODE_EQUALS to '='.code,
                KeyEvent.KEYCODE_BACKSLASH to '\\'.code,
                KeyEvent.KEYCODE_LEFT_BRACKET to '['.code,
                KeyEvent.KEYCODE_RIGHT_BRACKET to ']'.code,
                KeyEvent.KEYCODE_SEMICOLON to ';'.code,
                KeyEvent.KEYCODE_APOSTROPHE to '\''.code,
                KeyEvent.KEYCODE_COMMA to ','.code,
                KeyEvent.KEYCODE_PERIOD to '.'.code,
                KeyEvent.KEYCODE_SLASH to '/'.code,
                KeyEvent.KEYCODE_SPACE to Retrok.SPACE,
                KeyEvent.KEYCODE_DEL to Retrok.BACKSPACE,
                KeyEvent.KEYCODE_FORWARD_DEL to Retrok.DELETE,
                KeyEvent.KEYCODE_TAB to Retrok.TAB,
                KeyEvent.KEYCODE_ESCAPE to Retrok.ESCAPE,
                KeyEvent.KEYCODE_ENTER to Retrok.RETURN,
                KeyEvent.KEYCODE_NUMPAD_ENTER to Retrok.RETURN,
                KeyEvent.KEYCODE_CAPS_LOCK to Retrok.CAPSLOCK,
                KeyEvent.KEYCODE_SHIFT_LEFT to Retrok.LSHIFT,
                KeyEvent.KEYCODE_SHIFT_RIGHT to Retrok.RSHIFT,
                KeyEvent.KEYCODE_CTRL_LEFT to Retrok.LCTRL,
                KeyEvent.KEYCODE_CTRL_RIGHT to Retrok.RCTRL,
                KeyEvent.KEYCODE_ALT_LEFT to Retrok.LALT,
                KeyEvent.KEYCODE_ALT_RIGHT to Retrok.RALT,
                KeyEvent.KEYCODE_META_LEFT to Retrok.LSUPER,
                KeyEvent.KEYCODE_META_RIGHT to Retrok.RSUPER,
                KeyEvent.KEYCODE_INSERT to Retrok.INSERT,
                KeyEvent.KEYCODE_MOVE_HOME to Retrok.HOME,
                KeyEvent.KEYCODE_MOVE_END to Retrok.END,
                KeyEvent.KEYCODE_PAGE_UP to Retrok.PAGEUP,
                KeyEvent.KEYCODE_PAGE_DOWN to Retrok.PAGEDOWN,
                KeyEvent.KEYCODE_DPAD_UP to Retrok.UP,
                KeyEvent.KEYCODE_DPAD_DOWN to Retrok.DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT to Retrok.LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT to Retrok.RIGHT
            )
}
