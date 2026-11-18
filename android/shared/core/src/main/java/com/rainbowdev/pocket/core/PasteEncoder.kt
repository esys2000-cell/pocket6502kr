package com.rainbowdev.pocket.core

/**
 * Turns pasted text into the running machine's key codes
 * ([KeyboardNow.paste]), a piece at a time: a character, or a code the
 * machine's listings write ("{CLR}" on the C64). Line breaks are the
 * paste's ([newline]); what can't be typed is the paste's to swap for a
 * lookalike or leave out.
 */
interface PasteEncoder {
    /** The longest line the machine's BASIC takes; longer ones are flagged. */
    val maxLineLength: Int
    /** The key code that ends a line. */
    val newline: Byte
    /** The preview's one switch, the machine's other reading of the text; null when it has none. */
    val switch: PasteSwitch?

    /**
     * What [text] has at [at] (never a line break), read with the switch
     * [switchOn]: the longest piece the machine reads there.
     */
    fun read(text: String, at: Int, switchOn: Boolean): PasteRead
}

/** [PasteEncoder.switch]: off is the text as written; on, the machine's other reading of it. */
data class PasteSwitch(
    /** What the preview calls it: "UPPERCASE". */
    val label: String,
    val startsOn: Boolean
)

/** A piece of pasted text, as the machine reads it ([PasteEncoder.read]). */
sealed interface PasteRead {
    /** The characters of the text it is. */
    val length: Int

    /** It types [codes]; the preview shows it as [shown]. */
    data class Keys(val codes: List<Byte>, override val length: Int, val shown: String) : PasteRead {
        init {
            require(length > 0) { "a piece of text is a character or more" }
        }
    }

    /** A code written the machine's way ([code], as written) that it hasn't got: left out, and named in the preview. */
    data class Unknown(val code: String) : PasteRead {
        override val length: Int get() = code.length
    }

    /** A character the machine can't type: [character], a code point (an emoji is one, two chars of the text). */
    data class Untypable(val character: Int) : PasteRead {
        override val length: Int get() = Character.charCount(character)

        companion object {
            /** The character [text] has at [at]. */
            fun at(text: String, at: Int) = Untypable(text.codePointAt(at))
        }
    }
}
