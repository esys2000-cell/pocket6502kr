package com.rainbowdev.pocket.words

import android.content.res.AssetManager

/**
 * One word that can be suggested (INPUT → WORDS).
 *
 * @property text lower case, as it's typed: letters in English; any of the Apple's
 *   characters in a command list (`pr#6`, `call -151`).
 * @property kinds v verb, d direction, n noun, a adjective, p preposition, o other
 *   ("the": never first); "" when not known (most English words).
 * @property score how common the word is in its list: in English, its zipf frequency
 *   (about 0–8); in a command list, 0–1 by hand.
 */
data class Word(val text: String, val kinds: String = "", val score: Double = 0.0) {
    val isVerb get() = 'v' in kinds || 'd' in kinds
    val isNoun get() = 'n' in kinds || 'a' in kinds
    val isFiller get() = kinds == "o"
}

/**
 * One word list ([BuiltInWordList]), also kept in A–Z order so the words starting with
 * what's typed are one range, found by binary search: instant at English's 50,000
 * words. Immutable; build once, off the main thread.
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
        /** One word per line: `word<TAB>score<TAB>kinds`. Malformed lines are skipped. */
        fun parse(text: String): WordList = WordList(
            text.lineSequence().mapNotNull { line ->
                val cols = line.split('\t')
                val score = cols.getOrNull(1)?.toDoubleOrNull()
                if (cols[0].isEmpty() || score == null) null else Word(cols[0], cols.getOrElse(2) { "" }, score)
            }.toList()
        )

        /** [list] from the app's assets; null if missing. */
        fun load(assets: AssetManager, list: BuiltInWordList): WordList? = runCatching {
            parse(assets.open(list.asset).bufferedReader().use { it.readText() })
        }.getOrNull()
    }
}
