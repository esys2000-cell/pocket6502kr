package com.pocket6502.words

/**
 * Ranks the [vocabulary] for a [WordsLine]: the words the word being typed may become,
 * best first. With nothing typed, likely first or next words. Pure; the only place words
 * are ranked, so the bar and the wheel always agree.
 *
 * @param exhaustive tests only: with nothing typed, rank every word instead of stopping
 *   early (which relies on the list being commonest first).
 */
class Predictor(private val vocabulary: Vocabulary, internal val exhaustive: Boolean = false) {

    fun predict(line: WordsLine, max: Int): List<String> {
        val prefix = line.typing
        val top = Best(max)
        fun offer(word: Word) = top.offer(word.text, rank(word, prefix, line.startsCommand))
        if (prefix.isNotEmpty()) {
            vocabulary.startingWith(prefix).forEach(::offer)
        } else {
            // Nothing typed: every word fits. Commonest first, so stop once no later English
            // word can rank higher; near words can rank higher whatever their score.
            for (word in vocabulary.english.words) {
                if (!exhaustive && top.isFull && word.score + MAX_BONUS <= top.worst) break
                offer(word)
            }
            vocabulary.nearWords.forEach(::offer)
        }
        return top.texts
    }

    /**
     * English frequency, then: the word already typed in full first; verbs and directions
     * to start a command, nouns after; "the", "a"… last. A near word (screen, yours) ranks
     * at least as a common word.
     */
    private fun rank(word: Word, typed: String, startsCommand: Boolean): Double {
        var r = if (vocabulary.isNear(word.text)) maxOf(word.score, NEAR_FLOOR) else word.score
        if (word.text == typed) r += EXACT_BONUS
        if (if (startsCommand) word.isVerb else word.isNoun) r += KIND_BONUS
        if (word.isFiller) r -= KIND_BONUS
        return r
    }

    /** The [max] best-ranked texts seen so far, each once. */
    private class Best(private val max: Int) {
        private val ranked = ArrayList<Pair<String, Double>>(max + 1)
        val isFull get() = ranked.size == max
        val worst get() = ranked.last().second
        val texts get() = ranked.map { it.first }

        fun offer(text: String, rank: Double) {
            if (max <= 0 || (isFull && rank <= worst) || ranked.any { it.first == text }) return
            val at = ranked.indexOfFirst { rank > it.second }.takeIf { it >= 0 } ?: ranked.size
            ranked.add(at, text to rank)
            if (ranked.size > max) ranked.removeAt(ranked.lastIndex)
        }
    }

    private companion object {
        const val EXACT_BONUS = 1.5
        const val KIND_BONUS = 2.0
        /** The most a word gains over its score with nothing typed (its kind). */
        const val MAX_BONUS = KIND_BONUS
        /** About "from" or "back": a word the game or you just used is never buried. */
        const val NEAR_FLOOR = 6.0
    }
}
