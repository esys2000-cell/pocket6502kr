package com.pocket6502.words

/**
 * Every word that can be suggested: the [english] list, plus words from the Apple's
 * screen ([seen]) and your own ([saved]). Seen and saved words are "near" (the game or you
 * just used them): ranked at least as a common word, and suggested even when not English
 * (FROBOZZ, names). [hidden] words (flicked away) are never near. Immutable; cheap to
 * rebuild when the screen or your words change (the English index is shared).
 */
class Vocabulary(
    val english: WordList,
    seen: Collection<String> = emptyList(),
    saved: Collection<String> = emptyList(),
    hidden: Set<String> = emptySet()
) {
    private val near: Set<String> = (seen.asSequence() + saved).filter { it !in hidden }.toSet()

    /** The near words as words: English ones with their kinds and score, others plain. */
    val nearWords: List<Word> = near.map { english[it] ?: Word(it) }

    /** The near words the English list lacks, with their key codes. */
    private val extra: List<Pair<String, Word>> = nearWords.filter { it.text !in english }
        .mapNotNull { w -> Keypad.code(w.text)?.let { it to w } }

    fun isNear(text: String) = text in near

    /** Every word whose key code starts with [prefix] (non-empty). */
    fun withCode(prefix: String): Sequence<Word> =
        english.withCode(prefix) + extra.asSequence().filter { it.first.startsWith(prefix) }.map { it.second }
}
