package com.rainbowdev.pocket.words

/** A word list that's on ([WordListChoice]), loaded. */
class LoadedWordList(val id: BuiltInWordList, val words: WordList)

/** A word to rank, and the list it's from: null for a word only on the screen or yours. */
data class Candidate(val word: Word, val list: BuiltInWordList?)

/**
 * Every word that can be suggested: the [lists] that are on, plus words from the Apple's
 * screen ([seen]) and your own ([saved]). Seen and saved words are "near" (the game or you
 * just used them): ranked at least as a common word, and suggested even when no list has
 * them (FROBOZZ, names). [hidden] words (flicked away) are never near. A word in several
 * lists is a candidate from each; [Predictor] keeps its best. Immutable; cheap to rebuild
 * when the screen or your words change (the lists' indexes are shared).
 */
class Vocabulary(
    val lists: List<LoadedWordList>,
    seen: Collection<String> = emptyList(),
    saved: Collection<String> = emptyList(),
    hidden: Set<String> = emptySet()
) {
    private val near: Set<String> = (seen.asSequence() + saved).filter { it !in hidden }.toSet()

    /** The near words, from each list that has them; plain when none does. */
    val nearWords: List<Candidate> = near.flatMap { text ->
        lists.mapNotNull { list -> list.words[text]?.let { Candidate(it, list.id) } }
            .ifEmpty { listOf(Candidate(Word(text), null)) }
    }

    /** The near words no list has. */
    private val extra: List<Candidate> = nearWords.filter { it.list == null }

    fun isNear(text: String) = text in near

    /** One of the lists that are on has [text] (a word you send isn't learnt then). */
    fun knows(text: String) = lists.any { text in it.words }

    /** Every word starting with [prefix] (non-empty, lower case), from each list that has it. */
    fun startingWith(prefix: String): Sequence<Candidate> =
        lists.asSequence().flatMap { list -> list.words.startingWith(prefix).map { Candidate(it, list.id) } } +
            extra.asSequence().filter { it.word.text.startsWith(prefix) }
}
