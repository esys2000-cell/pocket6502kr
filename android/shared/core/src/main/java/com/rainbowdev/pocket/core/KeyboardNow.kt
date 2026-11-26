package com.rainbowdev.pocket.core

/**
 * The running machine's keyboard as its ROMs and its state make it now
 * ([Capabilities.keyboardNow]): what its keys' fronts show, how pasted text
 * is typed, and what an unshifted letter types. A fixed keyboard's never
 * changes; the C64's follows its character set.
 */
data class KeyboardNow(
    val fronts: KeyFronts,
    val paste: PasteEncoder,
    /** What a letter key types without SHIFT (or CAPS LOCK): the II+'s capitals, the IIe's small letters. */
    val unshiftedLetters: LetterCase,
    /** Its keys lit now by the machine's own state ([KeyActionBehavior.LitByMachine]): the Atari's CAPS while it types capitals. */
    val lit: Set<String> = emptySet()
)

enum class LetterCase { CAPITALS, SMALL }

/** What a machine's keys show on their fronts, by action ([KeyCap.action]); a key not here shows none. */
data class KeyFronts(val byAction: Map<String, KeyFront>) {
    operator fun get(action: String): KeyFront? = byAction[action]

    companion object {
        val NONE = KeyFronts(emptyMap())
    }
}

/** What's printed on a key's front, beside its top: what it types with a modifier. Its [marks] go left to right. */
data class KeyFront(val marks: List<FrontMark>)

/** One thing printed on a key's front: [look], typed with any of [typedWith] held (modifier keys' actions). */
data class FrontMark(val look: MarkLook, val typedWith: Set<String>) {
    /** One of the keys that type it is down: it's what the key types next. */
    fun isNext(down: (String) -> Boolean): Boolean = typedWith.any(down)
}

sealed interface MarkLook {
    /** A glyph from the machine's own characters: rows top first, 8 pixels each, the high bit leftmost. */
    data class Glyph(val rows: List<Int>) : MarkLook {
        init {
            require(rows.all { it in 0..0xFF }) { "a glyph's row is 8 pixels" }
        }
    }

    /** Words printed on the key ("BLK", "RVS ON"). */
    data class Word(val text: String) : MarkLook
}

/** [Capabilities.keyboardNow]: the keyboard as it is now. */
fun interface KeyboardNowPort {
    /**
     * Now; null while nothing runs, or while the machine doesn't show what
     * its keyboard is (the keyboard is then as it was). Cheap to poll: the
     * same instance until something changes.
     */
    fun read(): KeyboardNow?
}

/**
 * A family's keys as its models switch on ([PowerOnKeys]): what they show
 * while nothing runs, so the keys are right before the machine starts.
 */
fun interface PowerOnFronts {
    /**
     * [model]'s fronts at power on, from the ROMs in [romDirectory]
     * ([BootRoms.directoryFor]: the ones its next start reads); [KeyFronts.NONE]
     * when they aren't there or aren't its ROMs. Reads files.
     */
    fun read(model: MachineModel, romDirectory: String?): KeyFronts

    companion object {
        /** A family whose keys have nothing on their fronts. */
        val NONE = PowerOnFronts { _, _ -> KeyFronts.NONE }
    }
}
