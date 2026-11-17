package com.pocket6502.apple.input

import android.view.KeyEvent
import com.rainbowdev.pocket.core.PhysicalKeyResult.Key
import com.rainbowdev.pocket.core.PhysicalKeyResult.MachineButton
import com.rainbowdev.pocket.core.PhysicalKeyResult.PassThrough
import com.rainbowdev.pocket.core.PhysicalKeyResult.Swallow
import org.junit.Assert.assertEquals
import org.junit.Test

class ApplePhysicalKeysTest {
    private fun iie(keyCode: Int, typed: Char? = null, ctrl: Boolean = false, caps: Boolean = true) =
        ApplePhysicalKeys.map(keyCode, typed?.code ?: 0, ctrl, AppleKeyboardFamily.APPLE_IIE, caps)

    private fun ii(keyCode: Int, typed: Char? = null, ctrl: Boolean = false) =
        ApplePhysicalKeys.map(keyCode, typed?.code ?: 0, ctrl, AppleKeyboardFamily.APPLE_II, true)

    @Test
    fun capsOnGivesCapitalsOnTheIIe() {
        assertEquals(Key('A'.code), iie(KeyEvent.KEYCODE_A, 'a'))
    }

    @Test
    fun capsOffGivesWhatYouTypeOnTheIIe() {
        assertEquals(Key('a'.code), iie(KeyEvent.KEYCODE_A, 'a', caps = false))
        assertEquals(Key('A'.code), iie(KeyEvent.KEYCODE_A, 'A', caps = false))
    }

    @Test
    fun appleIIAlwaysGetsCapitals() {
        assertEquals(Key('A'.code), ii(KeyEvent.KEYCODE_A, 'a'))
    }

    @Test
    fun symbolsComeFromWhatTheKeyboardTypes() {
        // Shift+2 types '@' on a US keyboard, '"' on a UK one: send what it typed.
        assertEquals(Key('@'.code), iie(KeyEvent.KEYCODE_2, '@'))
        assertEquals(Key('"'.code), iie(KeyEvent.KEYCODE_2, '"'))
    }

    @Test
    fun ctrlSendsControlCodes() {
        assertEquals(Key(0x13), iie(KeyEvent.KEYCODE_S, 's', ctrl = true))
        assertEquals(Key(0x03), ii(KeyEvent.KEYCODE_C, 'c', ctrl = true))
        // Ctrl with a key that has no control code does nothing.
        assertEquals(Swallow, iie(KeyEvent.KEYCODE_1, '1', ctrl = true))
    }

    @Test
    fun specialKeys() {
        assertEquals(Key(AppleKeyCodes.RETURN), iie(KeyEvent.KEYCODE_ENTER))
        assertEquals(Key(AppleKeyCodes.RETURN), iie(KeyEvent.KEYCODE_NUMPAD_ENTER))
        assertEquals(Key(AppleKeyCodes.ESCAPE), iie(KeyEvent.KEYCODE_ESCAPE))
        assertEquals(Key(AppleKeyCodes.TAB), iie(KeyEvent.KEYCODE_TAB))
        assertEquals(Key(AppleKeyCodes.SPACE), iie(KeyEvent.KEYCODE_SPACE, ' '))
        assertEquals(Key(AppleKeyCodes.LEFT_ARROW), iie(KeyEvent.KEYCODE_DEL))
        assertEquals(Key(AppleKeyCodes.DELETE), iie(KeyEvent.KEYCODE_FORWARD_DEL))
    }

    @Test
    fun arrowKeys() {
        assertEquals(Key(AppleKeyCodes.LEFT_ARROW), iie(KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(Key(AppleKeyCodes.RIGHT_ARROW), iie(KeyEvent.KEYCODE_DPAD_RIGHT))
        assertEquals(Key(AppleKeyCodes.UP_ARROW), iie(KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(Key(AppleKeyCodes.DOWN_ARROW), iie(KeyEvent.KEYCODE_DPAD_DOWN))
    }

    @Test
    fun keysTheAppleIIDoesntHaveAreSwallowed() {
        assertEquals(Key(AppleKeyCodes.LEFT_ARROW), ii(KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(Swallow, ii(KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(Swallow, ii(KeyEvent.KEYCODE_DPAD_DOWN))
        assertEquals(Swallow, ii(KeyEvent.KEYCODE_FORWARD_DEL))
        assertEquals(Swallow, ii(KeyEvent.KEYCODE_ALT_LEFT))
    }

    @Test
    fun altKeysAreTheAppleKeysOnTheIIe() {
        assertEquals(MachineButton(0), iie(KeyEvent.KEYCODE_ALT_LEFT))
        assertEquals(MachineButton(1), iie(KeyEvent.KEYCODE_ALT_RIGHT))
    }

    @Test
    fun systemKeysGoToAndroid() {
        assertEquals(PassThrough, iie(KeyEvent.KEYCODE_BACK))
        assertEquals(PassThrough, iie(KeyEvent.KEYCODE_VOLUME_UP))
        assertEquals(PassThrough, iie(KeyEvent.KEYCODE_CAPS_LOCK))
        assertEquals(PassThrough, iie(KeyEvent.KEYCODE_SHIFT_LEFT))
        assertEquals(PassThrough, iie(KeyEvent.KEYCODE_F1))
    }
}
