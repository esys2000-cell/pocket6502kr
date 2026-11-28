package com.rainbowdev.pocket.core

/** A key as the Full keyboard draws it. */
data class KeyCap(
    /** What it does ([KeyActions]). */
    val action: String,
    /** What the key says, short enough for its [width] ("CTL"). */
    val label: String = action,
    /** The character it types with SHIFT, drawn above [label] ("!" on 1); null when SHIFT doesn't change it. */
    val shifted: String? = null,
    /** Its width, in character keys. */
    val width: Float = 1f
)

/**
 * A keyboard's keys as the screen shows them ([KeyboardLayout.keys]): the Full
 * keyboard's [rows], SPLIT's strips and each key's [name]. The editor's palette
 * offers the rows' keys, and its SHIFT page their shifted characters.
 */
abstract class KeyboardKeys {
    /** As on the machine, row by row; each action once (the two SHIFTs are LSHIFT and RSHIFT). */
    abstract val rows: List<List<KeyCap>>

    /**
     * One SPLIT strip's keys on [layer], each one this keyboard has ([com.rainbowdev.pocket.core.NONE]:
     * an empty cell). The letters lie as [letters] says.
     */
    abstract fun split(layer: StripLayer, left: Boolean, letters: LetterLayout): List<String>

    /**
     * The key at the bottom left of SPLIT's left strip, by the thumb on every layer:
     * the machine's ←, which on the Apple goes back over a character. A keyboard
     * with no ← names its own (the Atari's BACK S).
     */
    open val splitBackKey: String = "←"

    /** [action]'s name in a cell (SPLIT, the palette, a placed key's default): "OA", "RETURN", "^S". */
    abstract fun name(action: String): String

    /** What [action]'s SPLIT cell says: its [name], but ⇧ for SHIFT. */
    open fun splitLabel(action: String): String = if (action == "LSHIFT") "⇧" else name(action)

    /** What [action]'s key on the Full keyboard says ([KeyCap.label]); null when it has no key there. */
    fun capLabel(action: String): String? = byAction[action]?.label

    private val caps by lazy { rows.flatten() }
    private val byAction by lazy { caps.associateBy(KeyCap::action) }

    /** The palette's keys: the rows', each by its [name]. */
    val paletteKeys: List<KeyDef> by lazy { caps.map { KeyDef(id = it.action, text = name(it.action), action = it.action) } }

    /** The palette's SHIFT page: the characters SHIFT types, each named for its key ("!" is "⇧1"). */
    val shiftedKeys: List<KeyDef> by lazy {
        caps.mapNotNull { cap -> cap.shifted?.let { KeyDef(id = "shift-${it[0].code}", text = "⇧" + cap.label, action = it) } }
    }

    /** The character SHIFT + [action] types; null when SHIFT doesn't change it. */
    fun shifted(action: String): String? = byAction[action]?.shifted

    /** [action]'s name on the palette: a shifted character's key ("⇧1"), else its [name]. */
    fun paletteName(action: String): String = shiftedKeys.firstOrNull { it.action == action }?.text ?: name(action)
}
