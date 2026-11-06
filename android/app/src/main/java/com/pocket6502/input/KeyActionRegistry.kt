package com.pocket6502.input

/**
 * Canonical Pocket6502 keyboard-action vocabulary.
 *
 * Physical key semantics come from the Apple II keyboard documented in
 * Understanding the Apple IIe. Native codes and Apple-button mappings mirror
 * the Android keyboard and Paddle adapters used by the AppleWin core.
 * Layout JSON files reference these stable action IDs but remain free to
 * choose their own key IDs, labels, geometry, and ordering.
 */
enum class KeyActionCategory {
    CHARACTER,
    NAVIGATION,
    MODIFIER,
    SYSTEM,
    APPLE_BUTTON,
    REPEAT,
    PLACEHOLDER
}

/**
 * A keyboard that models share: what keys it has, its layouts and its profiles.
 * Code asks what a family *has* ([hasLowerCase], [KeyActionRegistry.isSupported])
 * rather than which one it is, so a new family can't fall into another's case.
 */
enum class AppleKeyboardFamily(
    /** Lower case, CAPS LOCK and the ` key (the IIe and later); a II types capitals only. */
    val hasLowerCase: Boolean,
    /** What SOLID_APPLE is called on this keyboard. */
    val solidAppleLabel: String,
    /** The machine has a mouse, so its profiles may place touchpads and mouse buttons. */
    val hasMouse: Boolean = false
) {
    APPLE_II(hasLowerCase = false, solidAppleLabel = "SA"),
    APPLE_IIE(hasLowerCase = true, solidAppleLabel = "SA"),
    /** The IIe's keys for now; Solid Apple is the IIgs's Option key. */
    APPLE_IIGS(hasLowerCase = true, solidAppleLabel = "OPTION", hasMouse = true)
}

/** The IIe's keys that the II lacks are on the IIgs too. */
private val IIE_AND_IIGS = setOf(AppleKeyboardFamily.APPLE_IIE, AppleKeyboardFamily.APPLE_IIGS)

enum class KeyActionBehavior {
    CHARACTER,
    KEY,
    MOMENTARY_MODIFIER,
    TOGGLE_MODIFIER,
    /**
     * Open Apple / Solid Apple, held while pressed. The IIe wires them to fire
     * buttons 0 / 1; the IIgs has them as the Command and Option keys. The
     * engine decides ([com.pocket6502.core.EmulatorBridgeApi.nativeSetAppleKeys]).
     */
    APPLE_KEY,
    REPEAT,
    NONE
}

data class KeyActionMetadata(
    val action: String,
    val category: KeyActionCategory,
    val behavior: KeyActionBehavior,
    val nativeCode: Int? = null,
    /** [KeyActionBehavior.APPLE_KEY]: 0 Open Apple, 1 Solid Apple. */
    val appleKey: Int? = null,
    val supportedFamilies: Set<AppleKeyboardFamily> = AppleKeyboardFamily.entries.toSet()
) {
    val belongsInSpecialPalette: Boolean
        get() = category != KeyActionCategory.CHARACTER
}

object KeyActionRegistry {
    private val registered = listOf(
        KeyActionMetadata("ESC", KeyActionCategory.SYSTEM, KeyActionBehavior.KEY),
        KeyActionMetadata(
            "TAB",
            KeyActionCategory.SYSTEM,
            KeyActionBehavior.KEY,
            supportedFamilies = IIE_AND_IIGS
        ),
        KeyActionMetadata(
            "CTRL",
            KeyActionCategory.MODIFIER,
            KeyActionBehavior.MOMENTARY_MODIFIER,
            nativeCode = 0x103
        ),
        KeyActionMetadata(
            "LSHIFT",
            KeyActionCategory.MODIFIER,
            KeyActionBehavior.MOMENTARY_MODIFIER,
            nativeCode = 0x101
        ),
        KeyActionMetadata(
            "RSHIFT",
            KeyActionCategory.MODIFIER,
            KeyActionBehavior.MOMENTARY_MODIFIER,
            nativeCode = 0x102
        ),
        KeyActionMetadata(
            "CAPS",
            KeyActionCategory.MODIFIER,
            KeyActionBehavior.TOGGLE_MODIFIER,
            supportedFamilies = IIE_AND_IIGS
        ),
        KeyActionMetadata("SPC", KeyActionCategory.SYSTEM, KeyActionBehavior.KEY),
        KeyActionMetadata("RET", KeyActionCategory.SYSTEM, KeyActionBehavior.KEY),
        KeyActionMetadata(
            "DEL",
            KeyActionCategory.SYSTEM,
            KeyActionBehavior.KEY,
            supportedFamilies = IIE_AND_IIGS
        ),
        KeyActionMetadata(
            "OPEN_APPLE",
            KeyActionCategory.APPLE_BUTTON,
            KeyActionBehavior.APPLE_KEY,
            appleKey = 0,
            supportedFamilies = IIE_AND_IIGS
        ),
        KeyActionMetadata(
            "SOLID_APPLE",
            KeyActionCategory.APPLE_BUTTON,
            KeyActionBehavior.APPLE_KEY,
            appleKey = 1,
            supportedFamilies = IIE_AND_IIGS
        ),
        // Every Apple II has one. Here it resets only with CTRL held, as on a
        // IIe or IIgs, so a stray tap does nothing.
        KeyActionMetadata("RESET", KeyActionCategory.SYSTEM, KeyActionBehavior.KEY),
        KeyActionMetadata(
            "REPT",
            KeyActionCategory.REPEAT,
            KeyActionBehavior.REPEAT,
            nativeCode = 0x100,
            supportedFamilies = setOf(AppleKeyboardFamily.APPLE_II)
        ),
        KeyActionMetadata("←", KeyActionCategory.NAVIGATION, KeyActionBehavior.KEY),
        KeyActionMetadata("→", KeyActionCategory.NAVIGATION, KeyActionBehavior.KEY),
        KeyActionMetadata(
            "↑",
            KeyActionCategory.NAVIGATION,
            KeyActionBehavior.KEY,
            supportedFamilies = IIE_AND_IIGS
        ),
        KeyActionMetadata(
            "↓",
            KeyActionCategory.NAVIGATION,
            KeyActionBehavior.KEY,
            supportedFamilies = IIE_AND_IIGS
        ),
        KeyActionMetadata("NONE", KeyActionCategory.PLACEHOLDER, KeyActionBehavior.NONE)
    ).associateBy(KeyActionMetadata::action)

    fun metadata(action: String?): KeyActionMetadata? {
        if (action == null) return null
        registered[action]?.let { return it }
        return action
            .takeIf { it.length == 1 && it[0].code in 0x00..0x7f }
            ?.let {
                KeyActionMetadata(
                    action = action,
                    category = KeyActionCategory.CHARACTER,
                    behavior = KeyActionBehavior.CHARACTER
                )
            }
    }

    fun isValid(action: String?): Boolean = metadata(action) != null

    fun isSupported(action: String?, family: AppleKeyboardFamily): Boolean =
        metadata(action)?.supportedFamilies?.contains(family) == true

    fun paletteLabel(action: String, text: String): String = when (action) {
        "LSHIFT" -> "LSHIFT"
        "RSHIFT" -> "RSHIFT"
        else -> text
    }

    /** Characters offered by the palette's ⇧ SHIFT mode, the same on every model. */
    const val SHIFTED_CHARACTERS = "!@#$%^&*()_+:\"<>?{}|~"

    /** The unshifted key for each of [SHIFTED_CHARACTERS], as on the Apple IIe keyboard. */
    private const val SHIFTED_FROM = "1234567890-=;',./[]\\`"

    /**
     * Default label for a shifted character's key, e.g. "!" → "⇧1", or null
     * if [action] isn't one of [SHIFTED_CHARACTERS].
     */
    fun shiftedLabel(action: String): String? {
        if (action.length != 1) return null
        val index = SHIFTED_CHARACTERS.indexOf(action[0])
        return if (index < 0) null else "⇧" + SHIFTED_FROM[index]
    }

    /** The raw control character for Ctrl+[letter], e.g. 'S' → "\u0013". */
    fun ctrlAction(letter: Char): String = (letter.uppercaseChar().code and 0x1F).toChar().toString()

    /** True for single-character actions that are control codes (Ctrl-@ … Ctrl-_). */
    fun isControlCharacter(action: String?): Boolean =
        action != null && action.length == 1 && action[0].code < 0x20

    /**
     * How an action is shown when there's no label: control codes as "^S",
     * everything else as-is.
     */
    fun displayLabel(action: String): String =
        if (isControlCharacter(action)) "^" + (action[0].code + 0x40).toChar() else action
}
