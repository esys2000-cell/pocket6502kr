package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.KeyActionBehavior
import com.rainbowdev.pocket.core.JoystickKind
import com.rainbowdev.pocket.core.KeyActionCategory
import com.rainbowdev.pocket.core.KeyActionMetadata
import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.core.KeyActions
import com.rainbowdev.pocket.core.KeyboardKeys
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.Modifiers
import com.rainbowdev.pocket.core.DeviceControlNames
import com.rainbowdev.pocket.core.DeviceControls
import com.rainbowdev.pocket.core.FireButtons
import com.rainbowdev.pocket.core.PortInput
import com.rainbowdev.pocket.core.PhysicalKeyResult
import com.rainbowdev.pocket.libretro.KeyStroke

/**
 * The C64's keyboard. Its keys are vice-libretro's positional keymap's
 * (`retrodep/arch_keymap.c`): each C64 key is the RETROK key in its place
 * on a PC keyboard, and SHIFT, C= and CTRL are keys the core holds, so
 * [encode] needs no modifiers. What a key types with them is the KERNAL's
 * ([C64RomKeyboard]).
 *
 * The C64's ↑, ← and £ keys are the characters `^`, `_` and `\`, their
 * PETSCII codes, as petcat writes them in ASCII.
 */
object C64Keyboard : KeyboardLayout {
    private val C64_ACTIONS = listOf(
        KeyActionMetadata("RUN_STOP", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
        KeyActionMetadata("RESTORE", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
        KeyActionMetadata("CBM", KeyActionCategory.MODIFIER, KeyActionBehavior.MomentaryModifier),
        // A locking key, as the real one latches: down at the C64 until pressed again.
        KeyActionMetadata("SHIFT_LOCK", KeyActionCategory.MODIFIER, KeyActionBehavior.Lock),
        KeyActionMetadata("CLR_HOME", KeyActionCategory.NAVIGATION, KeyActionBehavior.Key)
    ) + (1..8).map { KeyActionMetadata("F$it", KeyActionCategory.SYSTEM, KeyActionBehavior.Key) }

    override val id: String = "C64"
    override val hasLowerCase: Boolean = false
    override val deviceControls = DeviceControls(
        C64PortDevice.TITLE,
        setOf(PortInput.Mouse, PortInput.Dial),
        mouseButtons = listOf(DeviceControlNames.LEFT_BUTTON, DeviceControlNames.RIGHT_BUTTON)
    )
    override val title: String = "Commodore 64"
    override val tabLabel: String = "C64"
    override val gamepadProfileId: String = "game-controller-c64"
    override val padStartKey: String = "RET"
    override val padSelectKey: String = "RUN_STOP"
    override val fireButtons: FireButtons = FireButtons.FIRE
    override val joystick: JoystickKind = JoystickKind.DIGITAL
    override val hintedKey: String? = null

    override val actions = KeyActions(KeyActionRegistry.SHARED.filter { it.action !in setOf("ESC", "TAB", "CAPS") } + C64_ACTIONS)

    override val keys: KeyboardKeys get() = C64Keys

    override fun encode(action: String, modifiers: Modifiers): Int? = strokeFor(action)?.code

    override fun physical(keyCode: Int, typedChar: Int, ctrl: Boolean, capsLock: Boolean): PhysicalKeyResult =
        C64PhysicalKeys.map(keyCode)

    /** The keys [action] presses; null when the C64 has no key for it. */
    fun strokeFor(action: String): KeyStroke? =
        C64KeyTable.NAMED[action] ?: action.singleOrNull()?.uppercaseChar()?.let(C64KeyTable.CHARACTERS::get)
}

/** The C64's keys, as the core's positional keymap places them. */
internal object C64KeyTable {
    /** The keys with names, not characters. */
    val NAMED: Map<String, KeyStroke> = mapOf(
        "SPC" to Retrok.SPACE,
        "RET" to Retrok.RETURN,
        "DEL" to Retrok.BACKSPACE,
        "←" to Retrok.LEFT,
        "→" to Retrok.RIGHT,
        "↑" to Retrok.UP,
        "↓" to Retrok.DOWN,
        "CTRL" to Retrok.TAB,
        "LSHIFT" to Retrok.LSHIFT,
        "RSHIFT" to Retrok.RSHIFT,
        "RUN_STOP" to Retrok.ESCAPE,
        "RESTORE" to Retrok.PAGEUP,
        "CBM" to Retrok.LCTRL,
        // On the C64's matrix SHIFT LOCK is left SHIFT, held down by its latch.
        "SHIFT_LOCK" to Retrok.LSHIFT,
        "CLR_HOME" to Retrok.HOME
    ).mapValues { KeyStroke(it.value) } + (1..8).associate { "F$it" to KeyStroke(Retrok.F1 + it - 1) }

    /** The key each of the C64's character keys is, by what it types unshifted. */
    private val UNSHIFTED: Map<Char, Int> =
        ('A'..'Z').associateWith { Retrok.A + (it - 'A') } +
            ('0'..'9').associateWith { Retrok.ZERO + (it - '0') } +
            mapOf(
                ' ' to Retrok.SPACE,
                '+' to Retrok.MINUS,
                '-' to Retrok.EQUALS,
                '\\' to Retrok.INSERT,
                '@' to Retrok.LEFTBRACKET,
                '*' to Retrok.RIGHTBRACKET,
                '^' to Retrok.DELETE,
                ':' to Retrok.SEMICOLON,
                ';' to Retrok.QUOTE,
                '=' to Retrok.BACKSLASH,
                ',' to Retrok.COMMA,
                '.' to Retrok.PERIOD,
                '/' to Retrok.SLASH,
                '_' to Retrok.BACKQUOTE
            )

    /** The characters SHIFT types on the C64's keys, by what the key types unshifted. */
    val SHIFTED: Map<Char, Char> = "123456789,./:;".zip("!\"#$%&'()<>?[]").toMap()

    /** Every character the C64 can type, and its keys. */
    val CHARACTERS: Map<Char, KeyStroke> =
        UNSHIFTED.mapValues { KeyStroke(it.value) } +
            SHIFTED.entries.associate { (key, shifted) -> shifted to KeyStroke(UNSHIFTED.getValue(key), Retrok.LSHIFT) }
}

/** libretro's key codes (libretro.h) that the C64's keys use. */
internal object Retrok {
    const val BACKSPACE = 8
    const val TAB = 9
    const val RETURN = 13
    const val ESCAPE = 27
    const val SPACE = 32
    const val QUOTE = 39
    const val COMMA = 44
    const val MINUS = 45
    const val PERIOD = 46
    const val SLASH = 47
    const val ZERO = 48
    const val SEMICOLON = 59
    const val EQUALS = 61
    const val LEFTBRACKET = 91
    const val BACKSLASH = 92
    const val RIGHTBRACKET = 93
    const val BACKQUOTE = 96
    const val A = 97
    const val DELETE = 127
    const val UP = 273
    const val DOWN = 274
    const val RIGHT = 275
    const val LEFT = 276
    const val INSERT = 277
    const val HOME = 278
    const val PAGEUP = 280
    const val F1 = 282
    const val RSHIFT = 303
    const val LSHIFT = 304
    const val LCTRL = 306
}
