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
 * `tools/words/build_word_lists.py`), indexed by big-key code so a press looks only at
 * the words that fit: instant at 50,000 words. Immutable; build once, off the main thread.
 */
class WordList(words: List<Word>) {

    /** Commonest first. */
    val words: List<Word> = words.sortedByDescending { it.score }

    private val known: Map<String, Word> = this.words.associateBy { it.text }

    /** Each word's key code ([Keypad.code]); words on no key can't be typed, so are left out. */
    private val codes: Array<String?> = Array(this.words.size) { Keypad.code(this.words[it].text) }

    /** Indexes of the typeable words, sorted by code: one run of presses is one range. */
    private val byCode: IntArray = this.words.indices.filter { codes[it] != null }
        .sortedBy { codes[it] }.toIntArray()

    /** Guesses a letter at a time for words not in the list. */
    val letters = LetterModel(this.words)

    operator fun contains(text: String) = text in known

    operator fun get(text: String): Word? = known[text]

    /** Every word whose key code starts with [prefix] (non-empty), in code order. */
    fun withCode(prefix: String): Sequence<Word> {
        var lo = 0
        var hi = byCode.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (codes[byCode[mid]]!! < prefix) lo = mid + 1 else hi = mid
        }
        return (lo until byCode.size).asSequence()
            .takeWhile { codes[byCode[it]]!!.startsWith(prefix) }
            .map { words[byCode[it]] }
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
