package com.pocket6502.words

import android.content.res.AssetManager

/**
 * One word that can be suggested (INPUT → WORDS).
 *
 * @property text lower case letters.
 * @property kinds v verb, d direction, n noun, a adjective, p preposition, o other
 *   ("the": never first); "" when not known (most English words).
 * @property score how common the word is in English (zipf, about 0–8).
 */
data class Word(val text: String, val kinds: String = "", val score: Double = 0.0) {
    val isVerb get() = 'v' in kinds || 'd' in kinds
    val isNoun get() = 'n' in kinds || 'a' in kinds
    val isFiller get() = kinds == "o"
}

/**
 * The English word list (`assets/word_lists/english.txt`, built by
 * `tools/words/build_word_lists.py`), also kept in A–Z order so the words starting with
 * what's typed are one range, found by binary search: instant at 50,000 words.
 * Immutable; build once, off the main thread.
 */
class WordList(words: List<Word>) {

    /** Commonest first. */
    val words: List<Word> = words.sortedByDescending { it.score }

    private val known: Map<String, Word> = this.words.associateBy { it.text }

    /** The same words in A–Z order. */
    private val byText: List<Word> = this.words.sortedBy { it.text }

    operator fun contains(text: String) = text in known

    operator fun get(text: String): Word? = known[text]

    /** Every word starting with [prefix] (non-empty, lower case), in A–Z order. */
    fun startingWith(prefix: String): Sequence<Word> {
        var lo = 0
        var hi = byText.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (byText[mid].text < prefix) lo = mid + 1 else hi = mid
        }
        return (lo until byText.size).asSequence()
            .map { byText[it] }
            .takeWhile { it.text.startsWith(prefix) }
    }

    companion object {
        private const val ASSET = "word_lists/english.txt"

        /** One word per line: `word<TAB>zipf<TAB>kinds`. Malformed lines are skipped. */
        fun parse(text: String): WordList = WordList(
            text.lineSequence().mapNotNull { line ->
                val cols = line.split('\t')
                val score = cols.getOrNull(1)?.toDoubleOrNull()
                if (cols[0].isEmpty() || score == null) null else Word(cols[0], cols.getOrElse(2) { "" }, score)
            }.toList()
        )

        /** The English list from the app's assets (debug app only for now); null if missing. */
        fun load(assets: AssetManager): WordList? = runCatching {
            parse(assets.open(ASSET).bufferedReader().use { it.readText() })
        }.getOrNull()
    }
}
