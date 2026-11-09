package com.rainbowdev.pocket.words

/**
 * The command being built: the words already in ([done]) and the characters of the word
 * being typed ([typing]). Lower case, as every word in WORDS is (the bar shows them in
 * capitals; the paste decides the case the Apple gets). Immutable; nothing reaches the
 * Apple until RETURN sends the whole line ([command]).
 */
data class WordsLine(
    val done: List<String> = emptyList(),
    val typing: String = ""
) {
    val isEmpty get() = done.isEmpty() && typing.isEmpty()

    /** The next word starts the command (verbs first) rather than following one (nouns). */
    val startsCommand get() = done.isEmpty()

    fun press(char: Char) = copy(typing = typing + char.lowercaseChar())

    /** [word] goes in, in place of what was being typed. */
    fun pick(word: String) = WordsLine(done + word)

    /** ←: the last character; with none, the last word is opened again to edit. */
    fun delete(): WordsLine = when {
        typing.isNotEmpty() -> copy(typing = typing.dropLast(1))
        done.isNotEmpty() -> WordsLine(done.dropLast(1), done.last())
        else -> this
    }

    /** The whole command, as the Apple will get it: the words, then what's being typed. */
    val command: String get() = (done + typing).filter { it.isNotEmpty() }.joinToString(" ")
}
