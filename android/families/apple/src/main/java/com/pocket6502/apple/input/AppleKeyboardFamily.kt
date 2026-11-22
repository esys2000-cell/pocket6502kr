package com.pocket6502.apple.input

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
import com.rainbowdev.pocket.core.FireButton
import com.rainbowdev.pocket.core.FireButtons
import com.rainbowdev.pocket.core.KeyFronts
import com.rainbowdev.pocket.core.KeyboardNow
import com.rainbowdev.pocket.core.LetterCase
import com.rainbowdev.pocket.core.PasteEncoder
import com.rainbowdev.pocket.core.PasteRead
import com.rainbowdev.pocket.core.PasteSwitch
import com.rainbowdev.pocket.core.PhysicalKeyResult
import com.rainbowdev.pocket.core.PortInput

/** The DIAL and PADDLE FIRE: paddle 0 and its button, in every Apple's game port. */
private val PADDLES = DeviceControls("PADDLES", setOf(PortInput.Dial))

/** The IIgs's: its mouse too. */
private val MOUSE_OR_PADDLES = DeviceControls(
    "MOUSE OR PADDLES",
    setOf(PortInput.Mouse, PortInput.Dial),
    mouseButtons = listOf(DeviceControlNames.MOUSE_BUTTON)
)

/**
 * A keyboard that Apple models share: what keys it has, its layouts and its profiles.
 * Code asks what a family *has* ([hasLowerCase], [has]) rather than which one it is,
 * so a new family can't fall into another's case.
 */
enum class AppleKeyboardFamily(
    override val title: String,
    override val tabLabel: String,
    /** Lower case, CAPS LOCK and the ` key (the IIe and later); a II types capitals only. */
    override val hasLowerCase: Boolean,
    /** What SOLID_APPLE is called on this keyboard. */
    val solidAppleLabel: String,
    override val gamepadProfileId: String,
    /** The paddles its game port takes (the DIAL, paddle 0), and the IIgs's mouse. */
    override val deviceControls: DeviceControls,
    override val hintedKey: String? = null,
    /** [KeyActionRegistry]'s actions this keyboard has no key for. */
    lacks: Set<String>
) : KeyboardLayout {
    APPLE_II(
        title = "Apple II",
        tabLabel = "APPLE II",
        hasLowerCase = false,
        solidAppleLabel = "SA",
        gamepadProfileId = "game-controller-ii",
        deviceControls = PADDLES,
        lacks = setOf("TAB", "CAPS", "DEL", "OPEN_APPLE", "SOLID_APPLE", "↑", "↓")
    ),
    APPLE_IIE(
        title = "Apple IIe",
        tabLabel = "APPLE IIe",
        hasLowerCase = true,
        solidAppleLabel = "SA",
        gamepadProfileId = "game-controller",
        deviceControls = PADDLES,
        lacks = setOf("REPT")
    ),
    /** The IIe's keys for now; Solid Apple is the IIgs's Option key. Its hint is the IIgs's Ctrl-Reset. */
    APPLE_IIGS(
        title = "Apple IIgs",
        tabLabel = "APPLE IIgs",
        hasLowerCase = true,
        solidAppleLabel = "OPTION",
        gamepadProfileId = "game-controller-gs",
        deviceControls = MOUSE_OR_PADDLES,
        hintedKey = "RESET",
        lacks = setOf("REPT")
    );

    override val id: String get() = name
    override val padStartKey: String get() = "RET"
    override val padSelectKey: String get() = "ESC"
    override val fireButtons: FireButtons get() = PADDLE_BUTTONS
    override val joystick: JoystickKind get() = JoystickKind.ANALOGUE

    override val actions = KeyActions((KeyActionRegistry.SHARED + APPLE_ACTIONS).filter { it.action !in lacks })

    override val keys: KeyboardKeys by lazy { AppleKeys(this) }

    override fun encode(action: String, modifiers: Modifiers): Int? {
        HELD_CODES[action]?.let { return it }
        var code = AppleKeyCodes.of(action) ?: return null
        if (modifiers.shift) {
            keys.shifted(action)?.let { code = it[0].code }
        } else if (hasLowerCase && !modifiers.capsLock && action.length == 1 && action[0] in 'A'..'Z') {
            code = action[0].lowercaseChar().code
        }
        if (modifiers.ctrl) code = AppleKeyCodes.withCtrl(code) ?: code
        return code
    }

    override fun physical(keyCode: Int, typedChar: Int, ctrl: Boolean, capsLock: Boolean): PhysicalKeyResult =
        ApplePhysicalKeys.map(keyCode, typedChar, ctrl, this, capsLock)

    /** The keyboard of a machine running with it ([com.rainbowdev.pocket.core.Capabilities.keyboardNow]): fixed. */
    val now: KeyboardNow by lazy {
        KeyboardNow(KeyFronts.NONE, AppleText(this), if (hasLowerCase) LetterCase.SMALL else LetterCase.CAPITALS)
    }

    companion object {
        /** The paddles' two buttons, and both held at once. */
        private val PADDLE_BUTTONS = FireButtons(
            listOf(FireButton("B0", held = 0b01), FireButton("B1", held = 0b10), FireButton("B0+B1", held = 0b11))
        )

        /** The engines' codes for keys held with another: the modifiers and the II's REPT. */
        private val HELD_CODES = mapOf(
            "REPT" to 0x100,
            "LSHIFT" to 0x101,
            "RSHIFT" to 0x102,
            "CTRL" to 0x103
        )
    }
}

/** The Apple's own actions, beside [KeyActionRegistry]'s shared ones. */
private val APPLE_ACTIONS = listOf(
    KeyActionMetadata("OPEN_APPLE", KeyActionCategory.MACHINE_BUTTON, KeyActionBehavior.MachineButton(0)),
    KeyActionMetadata("SOLID_APPLE", KeyActionCategory.MACHINE_BUTTON, KeyActionBehavior.MachineButton(1)),
    // Every Apple II has one. Here it resets only with CTRL held, as on a
    // IIe or IIgs, so a stray tap does nothing.
    KeyActionMetadata("RESET", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
    KeyActionMetadata("REPT", KeyActionCategory.REPEAT, KeyActionBehavior.Repeat)
)

/** The key codes both Apple engines take: ASCII, plus a few of their own. */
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
    /** The RESET key alone: does nothing (it needs CTRL). */
    const val RESET = 0x104
    /** CTRL + RESET: the engine's Ctrl-Reset. */
    const val CTRL_RESET = 0x105

    /** [action]'s code with no modifier held, or null if it isn't a key. */
    fun of(action: String): Int? = when (action) {
        "←" -> LEFT_ARROW
        "→" -> RIGHT_ARROW
        "↑" -> UP_ARROW
        "↓" -> DOWN_ARROW
        "SPC" -> SPACE
        "RET" -> RETURN
        "ESC" -> ESCAPE
        "TAB" -> TAB
        "DEL" -> DELETE
        "RESET" -> RESET
        else -> if (action.length == 1) action[0].code else null
    }

    /**
     * [code] with CTRL held, as the Apple's keyboard sends it: a control code
     * for @ … _ and the letters, Ctrl-Reset for RESET; null if CTRL doesn't
     * change it (digits, punctuation, arrows …).
     */
    fun withCtrl(code: Int): Int? = when (code) {
        RESET -> CTRL_RESET
        in 0x40..0x7F -> code and 0x1F
        else -> null
    }
}

/**
 * Pasted text as an Apple [keyboard] types it: printable ASCII, RETURN
 * ending each line. UPPERCASE (on to start without lower case) types
 * letters as capitals.
 */
class AppleText(keyboard: KeyboardLayout) : PasteEncoder {
    override val maxLineLength: Int get() = MAX_LINE_LENGTH
    override val newline: Byte = AppleKeyCodes.RETURN.toByte()
    override val switch = PasteSwitch("UPPERCASE", startsOn = !keyboard.hasLowerCase)

    override fun read(text: String, at: Int, switchOn: Boolean): PasteRead {
        val c = text[at].let { if (switchOn) it.uppercaseChar() else it }
        return if (c in ' '..'~') PasteRead.Keys(listOf(c.code.toByte()), 1, c.toString()) else PasteRead.Untypable.at(text, at)
    }

    companion object {
        /** Applesoft and the Monitor stop accepting a line after 239 characters. */
        const val MAX_LINE_LENGTH = 239
    }
}
