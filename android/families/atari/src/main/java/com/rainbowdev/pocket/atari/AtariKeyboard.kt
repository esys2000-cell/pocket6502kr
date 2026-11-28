package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.CursorKeys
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
import com.rainbowdev.pocket.libretro.TypingTable

/**
 * The Atari's keyboard: the XL's keys, and the console keys START, SELECT,
 * OPTION and RESET beside them. Each key is the RETROK key the core reads
 * as it (`platform.c`'s `PLATFORM_Keyboard`), and SHIFT and CTRL are keys
 * held down with it, as on the Atari; with them a key gives what the real
 * keyboard does (tools/patches/atari800-libretro/0005: SHIFT and `<` is
 * CLEAR, CTRL and `-` the cursor up), so [encode] needs no modifiers.
 *
 * CAPS is the Atari's own key, whose state its OS keeps (lit while it
 * types capitals, [AtariStartKeyboard]): not the app's CAPS LOCK. The
 * Atari has no cursor keys of its own, so the shared arrows aren't its keys
 * (SHARED_MODULES_DESIGN.md 15.11, A-f): its arrows are CTRL with `- = + *`,
 * which the strips give one tap each ([ARROWS], A-g).
 */
object AtariKeyboard : KeyboardLayout {
    /** Its CAPS key. */
    const val CAPS = "CAPS"

    /**
     * The cursor arrows as the strips' keys: CTRL with the key each is printed
     * on ([AtariFronts]), up, left, down, right. Its own actions, not the shared
     * ↑ ← ↓ →, which would make a game controller's D-pad press them instead of
     * moving the joystick.
     */
    val ARROWS = CursorKeys(up = "CTRL_UP", left = "CTRL_LEFT", down = "CTRL_DOWN", right = "CTRL_RIGHT")

    private val ATARI_ACTIONS = listOf(
        KeyActionMetadata(CAPS, KeyActionCategory.SYSTEM, KeyActionBehavior.LitByMachine),
        KeyActionMetadata("INVERSE", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
        KeyActionMetadata("BREAK", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
        KeyActionMetadata("HELP", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
        KeyActionMetadata("START", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
        KeyActionMetadata("SELECT", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
        KeyActionMetadata("OPTION", KeyActionCategory.SYSTEM, KeyActionBehavior.Key),
        KeyActionMetadata("RESET", KeyActionCategory.SYSTEM, KeyActionBehavior.Key)
    ) + ARROWS.all.map { KeyActionMetadata(it, KeyActionCategory.NAVIGATION, KeyActionBehavior.Key) }

    /** The shared actions it has no key for: the app's CAPS LOCK (CAPS is its own), and cursor keys. */
    private val NOT_ITS_KEYS = setOf("CAPS", "←", "→", "↑", "↓")

    override val id: String = "ATARI"
    override val hasLowerCase: Boolean = true
    /** The dial and PADDLE FIRE, for the paddles ([AtariPortDevice]). */
    override val deviceControls = DeviceControls(AtariPortDevice.TITLE, setOf(PortInput.Dial))
    override val title: String = "Atari 8-bit"
    override val tabLabel: String = "ATARI"
    override val gamepadProfileId: String = "game-controller-atari"
    /** A game controller's START and SELECT are the Atari's own: most games start with START. */
    override val padStartKey: String = "START"
    override val padSelectKey: String = "SELECT"
    override val fireButtons: FireButtons = FireButtons.FIRE
    override val joystick: JoystickKind = JoystickKind.DIGITAL
    override val hintedKey: String? = null

    override val actions = KeyActions(KeyActionRegistry.SHARED.filter { it.action !in NOT_ITS_KEYS } + ATARI_ACTIONS)

    override val keys: KeyboardKeys get() = AtariKeys

    override fun encode(action: String, modifiers: Modifiers): Int? = strokeFor(action)?.code

    override fun physical(keyCode: Int, typedChar: Int, ctrl: Boolean, capsLock: Boolean): PhysicalKeyResult =
        AtariPhysicalKeys.map(keyCode)

    /** The keys [action] presses; null when the Atari has no key for it. */
    fun strokeFor(action: String): KeyStroke? =
        AtariKeyTable.NAMED[action] ?: action.singleOrNull()?.uppercaseChar()?.let(AtariKeyTable.CHARACTERS::get)
}

/** The Atari's keys, as the core reads them. */
internal object AtariKeyTable {
    /** The keys with names, not characters. */
    val NAMED: Map<String, KeyStroke> = mapOf(
        "SPC" to Retrok.SPACE,
        "RET" to Retrok.RETURN,
        "DEL" to Retrok.BACKSPACE,
        "ESC" to Retrok.ESCAPE,
        "TAB" to Retrok.TAB,
        "CTRL" to Retrok.LCTRL,
        "LSHIFT" to Retrok.LSHIFT,
        "RSHIFT" to Retrok.RSHIFT,
        "CAPS" to Retrok.CAPSLOCK,
        "INVERSE" to Retrok.BACKQUOTE,
        "BREAK" to Retrok.PAUSE,
        "HELP" to Retrok.F6,
        "START" to Retrok.F4,
        "SELECT" to Retrok.F3,
        "OPTION" to Retrok.F2,
        "RESET" to Retrok.F5
    ).mapValues { KeyStroke(it.value) } + with(AtariKeyboard.ARROWS) {
        mapOf(up to Retrok.MINUS, down to Retrok.EQUALS, left to Retrok.PLUS, right to Retrok.ASTERISK)
    }.mapValues { KeyStroke(it.value, Retrok.LCTRL) }

    /** The key each of the Atari's character keys is, by what it types unshifted. */
    private val UNSHIFTED: Map<Char, Int> =
        ('A'..'Z').associateWith { Retrok.A + (it - 'A') } +
            ('0'..'9').associateWith { Retrok.ZERO + (it - '0') } +
            mapOf(
                ' ' to Retrok.SPACE,
                '<' to Retrok.LESS,
                '>' to Retrok.GREATER,
                '-' to Retrok.MINUS,
                '=' to Retrok.EQUALS,
                '+' to Retrok.PLUS,
                '*' to Retrok.ASTERISK,
                ';' to Retrok.SEMICOLON,
                ',' to Retrok.COMMA,
                '.' to Retrok.PERIOD,
                '/' to Retrok.SLASH
            )

    /** The characters SHIFT types on the Atari's keys, by what the key types unshifted. */
    val SHIFTED: Map<Char, Char> = "1234567890-=+*;,./".zip("!\"#$%&'@()_|\\^:[]?").toMap()

    /** Every character the Atari can type, and its keys. */
    val CHARACTERS: Map<Char, KeyStroke> =
        UNSHIFTED.mapValues { KeyStroke(it.value) } +
            SHIFTED.entries.associate { (key, shifted) -> shifted to KeyStroke(UNSHIFTED.getValue(key), Retrok.LSHIFT) }

    /** ATASCII's end of line: what RETURN types. */
    const val EOL = 0x9B

    /**
     * How each ATASCII code is typed ([AtariPaste]'s codes): a small letter
     * is its key, a capital the key with SHIFT (with the OS's caps on, both
     * type the capital, as on the Atari); every other character its keys;
     * [EOL] RETURN.
     */
    val TYPING: TypingTable = TypingTable.of(buildMap {
        for ((character, stroke) in CHARACTERS) {
            if (character in 'A'..'Z') {
                put(character.lowercaseChar().code, stroke)
                put(character.code, KeyStroke(stroke.key, Retrok.LSHIFT))
            } else {
                put(character.code, stroke)
            }
        }
        put(EOL, KeyStroke(Retrok.RETURN))
    })
}

/** libretro's key codes (libretro.h) that the Atari's keys use. */
internal object Retrok {
    const val BACKSPACE = 8
    const val TAB = 9
    const val RETURN = 13
    const val PAUSE = 19
    const val ESCAPE = 27
    const val SPACE = 32
    const val ASTERISK = 42
    const val PLUS = 43
    const val COMMA = 44
    const val MINUS = 45
    const val PERIOD = 46
    const val SLASH = 47
    const val ZERO = 48
    const val SEMICOLON = 59
    const val LESS = 60
    const val EQUALS = 61
    const val GREATER = 62
    const val BACKQUOTE = 96
    const val A = 97
    const val UP = 273
    const val DOWN = 274
    const val RIGHT = 275
    const val LEFT = 276
    const val F2 = 283
    const val F3 = 284
    const val F4 = 285
    const val F5 = 286
    const val F6 = 287
    const val CAPSLOCK = 301
    const val RSHIFT = 303
    const val LSHIFT = 304
    const val RCTRL = 305
    const val LCTRL = 306
}
