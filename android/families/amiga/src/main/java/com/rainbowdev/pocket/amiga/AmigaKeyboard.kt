package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.DeviceControls
import com.rainbowdev.pocket.core.FireButtons
import com.rainbowdev.pocket.core.JoystickKind
import com.rainbowdev.pocket.core.KeyActionBehavior
import com.rainbowdev.pocket.core.KeyActionCategory
import com.rainbowdev.pocket.core.KeyActionMetadata
import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.core.KeyActions
import com.rainbowdev.pocket.core.KeyboardKeys
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.Modifiers
import com.rainbowdev.pocket.core.PhysicalKeyResult
import com.rainbowdev.pocket.core.PortInput
import com.rainbowdev.pocket.libretro.KeyStroke

/**
 * The Amiga's keyboard: the A500's keys (US), each the RETROK key Amiberry
 * reads as it (its libretro `keyboard_cb`, then its PC keymap,
 * `osdep/keyboard.cpp`): HELP is the PC's Page Down, the Amiga keys its
 * Windows keys. SHIFT, CTRL, ALT and the Amiga keys are held with a key,
 * as on the machine, so [encode] needs no modifiers. CAPS LOCK is the
 * Amiga's own key, with its own light: not the app's. The keypad isn't on
 * screen; its ( and ) aren't reachable through the core's libretro keys.
 */
object AmigaKeyboard : KeyboardLayout {
    private val AMIGA_ACTIONS = listOf("CAPS", "HELP", "DELETE", "LALT", "RALT", "LAMIGA", "RAMIGA").map {
        KeyActionMetadata(it, KeyActionCategory.SYSTEM, KeyActionBehavior.Key)
    } + AmigaKeyTable.FUNCTION_KEYS.map { KeyActionMetadata(it, KeyActionCategory.SYSTEM, KeyActionBehavior.Key) }

    /** The app's CAPS LOCK isn't its key: CAPS is the Amiga's own. */
    private val NOT_ITS_KEYS = setOf("CAPS")

    override val id: String = "AMIGA"
    override val hasLowerCase: Boolean = true
    /** The touchpad and the mouse's two buttons, for the mouse ([AmigaPortDevice]). */
    override val deviceControls = DeviceControls(AmigaPortDevice.TITLE, setOf(PortInput.Mouse), mouseButtons = listOf("LEFT", "RIGHT"))
    override val title: String = "Amiga"
    override val tabLabel: String = "AMIGA"
    override val gamepadProfileId: String = "game-controller-amiga"
    /** A game controller's START is RETURN, its SELECT the Amiga's ESC. */
    override val padStartKey: String = "RET"
    override val padSelectKey: String = "ESC"
    override val fireButtons: FireButtons = FireButtons.FIRE
    override val joystick: JoystickKind = JoystickKind.DIGITAL
    override val hintedKey: String? = null

    override val actions = KeyActions(KeyActionRegistry.SHARED.filter { it.action !in NOT_ITS_KEYS } + AMIGA_ACTIONS)

    override val keys: KeyboardKeys get() = AmigaKeys

    override fun encode(action: String, modifiers: Modifiers): Int? = strokeFor(action)?.code

    override fun physical(keyCode: Int, typedChar: Int, ctrl: Boolean, capsLock: Boolean): PhysicalKeyResult =
        AmigaPhysicalKeys.map(keyCode)

    /**
     * The keys [action] presses; null when the Amiga has no key for it. A
     * letter key's action is its capital, as every keyboard's is: the key
     * alone, which types the small letter (SHIFT or CAPS make it capital).
     */
    fun strokeFor(action: String): KeyStroke? =
        AmigaKeyTable.NAMED[action] ?: action.singleOrNull()?.let { if (it in 'A'..'Z') it.lowercaseChar() else it }
            ?.let(AmigaKeyTable.CHARACTERS::get)
}
