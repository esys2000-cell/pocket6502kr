package com.rainbowdev.pocket.core

import android.view.KeyEvent

/**
 * The Orb's keyboards ([OrbModel]): SMALL types capitals only and has no
 * TAB, DEL, CAPS, ↑ or ↓ or machine buttons, but has REPT and a SHIFT LOCK
 * that latches (Insert on a physical keyboard); FULL has them but no SHIFT LOCK;
 * GRAND is FULL's with a mouse and a hinted RESET. Each has three fire buttons.
 */
enum class OrbKeyboard(
    override val title: String,
    override val tabLabel: String,
    override val hasLowerCase: Boolean,
    override val gamepadProfileId: String,
    override val deviceControls: DeviceControls? = null,
    override val hintedKey: String? = null,
    lacks: Set<String>
) : KeyboardLayout {
    SMALL("Orb Mark I", "MARK I", hasLowerCase = false, "orb-pad-small", lacks = setOf("TAB", "CAPS", "DEL", "ORB_A", "ORB_B", "↑", "↓")),
    FULL("Orb Mark III", "MARK III", hasLowerCase = true, "orb-pad", lacks = setOf("REPT", "SHIFT_LOCK")),
    GRAND("Orb Grand", "GRAND", hasLowerCase = true, "orb-pad-grand", deviceControls = DeviceControls.MOUSE, hintedKey = "RESET", lacks = setOf("REPT", "SHIFT_LOCK"));

    override val id: String get() = name
    override val padStartKey: String get() = "RET"
    override val padSelectKey: String get() = "ESC"
    override val fireButtons: FireButtons get() = TWO_BUTTONS_AND_BOTH
    override val joystick: JoystickKind get() = JoystickKind.ANALOGUE

    override val actions = KeyActions((KeyActionRegistry.SHARED + ORB_ACTIONS).filter { it.action !in lacks })

    override val keys: KeyboardKeys by lazy { OrbKeys(this) }

    override fun encode(action: String, modifiers: Modifiers): Int? {
        HELD_CODES[action]?.let { return it }
        var code = OrbKeyCodes.of(action) ?: return null
        if (modifiers.shift) {
            keys.shifted(action)?.let { code = it[0].code }
        } else if (hasLowerCase && !modifiers.capsLock && action.length == 1 && action[0] in 'A'..'Z') {
            code = action[0].lowercaseChar().code
        }
        if (modifiers.ctrl) code = OrbKeyCodes.withCtrl(code) ?: code
        return code
    }

    /**
     * A physical keyboard's key: what it types, capitals on SMALL or with
     * CAPS; the arrows, RETURN and so on as keys; the Alt keys hold the
     * machine buttons; Ctrl + Print Screen is CTRL + RESET. A key this
     * keyboard lacks is swallowed.
     */
    override fun physical(keyCode: Int, typedChar: Int, ctrl: Boolean, capsLock: Boolean): PhysicalKeyResult {
        fun ifHas(action: String, result: PhysicalKeyResult) = if (has(action)) result else PhysicalKeyResult.Swallow
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DEL -> return PhysicalKeyResult.Key(OrbKeyCodes.LEFT_ARROW)
            KeyEvent.KEYCODE_DPAD_RIGHT -> return PhysicalKeyResult.Key(OrbKeyCodes.RIGHT_ARROW)
            KeyEvent.KEYCODE_DPAD_UP -> return ifHas("↑", PhysicalKeyResult.Key(OrbKeyCodes.UP_ARROW))
            KeyEvent.KEYCODE_DPAD_DOWN -> return ifHas("↓", PhysicalKeyResult.Key(OrbKeyCodes.DOWN_ARROW))
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> return PhysicalKeyResult.Key(OrbKeyCodes.RETURN)
            KeyEvent.KEYCODE_ESCAPE -> return PhysicalKeyResult.Key(OrbKeyCodes.ESCAPE)
            KeyEvent.KEYCODE_TAB -> return PhysicalKeyResult.Key(OrbKeyCodes.TAB)
            KeyEvent.KEYCODE_SPACE -> return PhysicalKeyResult.Key(OrbKeyCodes.SPACE)
            KeyEvent.KEYCODE_FORWARD_DEL -> return ifHas("DEL", PhysicalKeyResult.Key(OrbKeyCodes.DELETE))
            KeyEvent.KEYCODE_INSERT -> return ifHas("SHIFT_LOCK", PhysicalKeyResult.Lock("SHIFT_LOCK"))
            KeyEvent.KEYCODE_ALT_LEFT -> return ifHas("ORB_A", PhysicalKeyResult.MachineButton(0))
            KeyEvent.KEYCODE_ALT_RIGHT -> return ifHas("ORB_B", PhysicalKeyResult.MachineButton(1))
            KeyEvent.KEYCODE_SYSRQ ->
                return if (ctrl) PhysicalKeyResult.Key(OrbKeyCodes.CTRL_RESET) else PhysicalKeyResult.PassThrough
        }
        if (typedChar !in 0x20..0x7E) return PhysicalKeyResult.PassThrough
        var code = typedChar
        if (code in 'a'.code..'z'.code && (!hasLowerCase || capsLock)) code -= 0x20
        if (ctrl) code = OrbKeyCodes.withCtrl(code) ?: return PhysicalKeyResult.Swallow
        return PhysicalKeyResult.Key(code)
    }

    /** An Orb running with this keyboard: fixed. */
    val now: KeyboardNow get() = KeyboardNow(KeyFronts.NONE, OrbText, if (hasLowerCase) LetterCase.SMALL else LetterCase.CAPITALS)

    private companion object {
        val HELD_CODES = mapOf("REPT" to 0x100, "LSHIFT" to 0x101, "RSHIFT" to 0x102, "CTRL" to 0x103, "SHIFT_LOCK" to 0x106)
        /** Shaped as the Apple's paddle buttons, so the shared tests cover a keyboard of several. */
        val TWO_BUTTONS_AND_BOTH = FireButtons(
            listOf(FireButton("B0", held = 0b01), FireButton("B1", held = 0b10), FireButton("B0+B1", held = 0b11))
        )
    }
}

/** The Orb's own actions: two machine buttons, RESET, REPT and SHIFT LOCK. */
private val ORB_ACTIONS = listOf(
    KeyActionMetadata("ORB_A", KeyActionCategory.MACHINE_BUTTON, KeyActionBehavior.MachineButton(0)),
    KeyActionMetadata("ORB_B", KeyActionCategory.MACHINE_BUTTON, KeyActionBehavior.MachineButton(1)),
    KeyActionMetadata("RESET", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
    KeyActionMetadata("REPT", KeyActionCategory.REPEAT, KeyActionBehavior.Repeat),
    KeyActionMetadata("SHIFT_LOCK", KeyActionCategory.MODIFIER, KeyActionBehavior.Lock)
)

/** The Orb's key codes: ASCII, plus RESET's. */
object OrbKeyCodes {
    const val LEFT_ARROW = 0x08
    const val RIGHT_ARROW = 0x15
    const val UP_ARROW = 0x0B
    const val DOWN_ARROW = 0x0A
    const val SPACE = 0x20
    const val RETURN = 0x0D
    const val ESCAPE = 0x1B
    const val TAB = 0x09
    const val DELETE = 0x7F
    const val RESET = 0x104
    const val CTRL_RESET = 0x105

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

    fun withCtrl(code: Int): Int? = when (code) {
        RESET -> CTRL_RESET
        in 0x40..0x7F -> code and 0x1F
        else -> null
    }
}

/** Pasted text as the Orb types it: printable ASCII, RETURN ending each line of up to 120. */
/** Pasted text as the Orb types it: printable ASCII, RETURN ending each line; UPPERCASE types the letters as capitals. */
object OrbText : PasteEncoder {
    const val MAX_LINE_LENGTH = 120

    override val maxLineLength: Int get() = MAX_LINE_LENGTH
    override val newline: Byte = OrbKeyCodes.RETURN.toByte()
    override val switch = PasteSwitch("UPPERCASE", startsOn = false)

    override fun read(text: String, at: Int, switchOn: Boolean): PasteRead {
        val c = text[at].let { if (switchOn) it.uppercaseChar() else it }
        return if (c in ' '..'~') PasteRead.Keys(listOf(c.code.toByte()), 1, c.toString()) else PasteRead.Untypable.at(text, at)
    }
}

private class OrbKeys(private val keyboard: OrbKeyboard) : KeyboardKeys() {
    override val rows: List<List<KeyCap>> = if (keyboard.hasLowerCase) listOf(
        listOf(KeyCap("ESC")) + keys("1234567890-=") + listOf(KeyCap("DEL", width = 1.5f), KeyCap("RESET")),
        listOf(KeyCap("TAB", width = 1.5f)) + keys("QWERTYUIOP[]\\"),
        listOf(CTRL) + keys("ASDFGHJKL;'") + RETURN,
        listOf(LEFT_SHIFT) + keys("ZXCVBNM,./") + RIGHT_SHIFT,
        listOf(KeyCap("CAPS", "CAP")) + keys("`") + listOf(
            KeyCap("ORB_A", "A*"), SPACE, KeyCap("ORB_B", "B*"), KeyCap("←"), KeyCap("→"), KeyCap("↓"), KeyCap("↑")
        )
    ) else listOf(
        listOf(KeyCap("ESC")) + keys("1234567890-=") + listOf(KeyCap("REPT"), KeyCap("RESET")),
        keys("QWERTYUIOP[]\\"),
        listOf(CTRL) + keys("ASDFGHJKL;'") + RETURN,
        listOf(LEFT_SHIFT) + keys("ZXCVBNM,./") + RIGHT_SHIFT,
        listOf(KeyCap("SHIFT_LOCK", "S/L"), SPACE, KeyCap("←"), KeyCap("→"))
    )

    override fun split(layer: StripLayer, left: Boolean, letters: LetterLayout): List<String> {
        val keys = when (layer) {
            StripLayer.LETTERS -> letters.strip(left, listOf("CTRL", "ESC") + if (keyboard.hasLowerCase) listOf("LSHIFT", "CAPS") else listOf("'", "REPT"))
            StripLayer.DIGITS -> characters(if (left) LEFT_DIGITS else RIGHT_DIGITS)
            StripLayer.KEYS -> if (left) listOf(
                NONE, NONE, "RESET",
                "TAB", KeyActionRegistry.ctrlAction('C'), KeyActionRegistry.ctrlAction('S'),
                "ORB_A", "ORB_B", "DEL",
                NONE, "↑", NONE,
                "←", "↓", "→"
            ) else List(3) { NONE } + characters(RARE_CHARACTERS)
        }
        return keys.map { if (it == NONE || keyboard.has(it)) it else NONE }
    }

    override fun name(action: String): String = when (action) {
        "SPC" -> "SPACE"
        "RET" -> "RETURN"
        "ORB_A" -> "A*"
        "ORB_B" -> "B*"
        else -> KeyActionRegistry.displayLabel(action)
    }

    private companion object {
        val CTRL = KeyCap("CTRL", "CTL", width = 1.3f)
        val RETURN = KeyCap("RET", width = 1.5f)
        val LEFT_SHIFT = KeyCap("LSHIFT", "SHF", width = 1.3f)
        val RIGHT_SHIFT = KeyCap("RSHIFT", "SHF", width = 1.3f)
        val SPACE = KeyCap("SPC", "SPACE", width = 4f)
        val SHIFTED = "1234567890-=[]\\;',./`".zip("!@#$%^&*()_+{}|:\"<>?~").toMap()

        fun keys(characters: String) = characters.map { KeyCap(it.toString(), shifted = SHIFTED[it]?.toString()) }
    }
}
