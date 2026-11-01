package com.pocket6502.words

/** One press while spelling a word: a big key (any of its letters) or one exact character. */
sealed interface WordKey {
    /** A big key: [Keypad.GROUPS]`[index]`, e.g. 0 = ABC. */
    data class Group(val index: Int) : WordKey

    /** One letter picked from a big key (held, or NEXT), or a digit / punctuation from 123. */
    data class Exact(val char: Char) : WordKey
}

/**
 * The command being built: the words already in ([done]) and the presses of the word
 * being spelled ([typing]). [byLetter]: NEXT was pressed, so this word is spelled a
 * letter at a time, not from the word list, until it goes in. Immutable; nothing reaches
 * the Apple until RETURN sends the whole line ([command]).
 */
data class WordsLine(
    val done: List<String> = emptyList(),
    val typing: List<WordKey> = emptyList(),
    val byLetter: Boolean = false
) {
    val isEmpty get() = done.isEmpty() && typing.isEmpty()

    /** The next word starts the command (verbs first) rather than following one (nouns). */
    val startsCommand get() = done.isEmpty()

    fun press(key: WordKey) = copy(typing = typing + key)

    /** [word] goes in, in place of what was being spelled. */
    fun pick(word: String) = WordsLine(done + word)

    /** ←: the last press; with none, the last word is opened again to edit, letter by letter. */
    fun delete(): WordsLine = when {
        typing.isNotEmpty() -> copy(typing = typing.dropLast(1), byLetter = byLetter && typing.size > 1)
        done.isNotEmpty() -> WordsLine(done.dropLast(1), done.last().map { WordKey.Exact(it) })
        else -> this
    }

    /** The whole command, with [spelled] as the word being spelled. */
    fun command(spelled: String): String = (done + spelled).filter { it.isNotEmpty() }.joinToString(" ")
}
