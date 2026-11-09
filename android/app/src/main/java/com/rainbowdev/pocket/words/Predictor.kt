package com.rainbowdev.pocket.words

/**
 * Ranks the [vocabulary] for a [WordsLine]: the words the word being typed may become,
 * best first. With nothing typed, likely first or next words. Pure; the only place words
 * are ranked, so the bar and the wheel always agree.
 *
 * @param exhaustive tests only: with nothing typed, rank every word instead of stopping
 *   early (which relies on each list being commonest first).
 */
class Predictor(private val vocabulary: Vocabulary, internal val exhaustive: Boolean = false) {

    fun predict(line: WordsLine, max: Int): List<String> {
        val prefix = line.typing
        val top = Best(max)
        fun offer(candidate: Candidate) = top.offer(candidate.word.text, rank(candidate, prefix, line.startsCommand))
        if (prefix.isNotEmpty()) {
            vocabulary.startingWith(prefix).forEach(::offer)
        } else {
            // Nothing typed: every word fits. Each list is commonest first, so stop it once
            // none of its later words can rank higher; near words can, whatever their score.
            for (list in vocabulary.lists) {
                val base = base(list.id)
                for (word in list.words.words) {
                    if (!exhaustive && top.isFull && base + word.score + MAX_BONUS <= top.worst) break
                    offer(Candidate(word, list.id))
                }
            }
            vocabulary.nearWords.forEach(::offer)
        }
        return top.texts
    }

    /**
     * Its list's base plus its score, then: the word already typed in full first; verbs
     * and directions to start a command, nouns after; "the", "a"… last. A near word
     * (screen, yours) ranks at least as a common word.
     */
    private fun rank(candidate: Candidate, typed: String, startsCommand: Boolean): Double {
        val word = candidate.word
        val score = base(candidate.list) + word.score
        var r = if (vocabulary.isNear(word.text)) maxOf(score, NEAR_FLOOR) else score
        if (word.text == typed) r += EXACT_BONUS
        if (if (startsCommand) word.isVerb else word.isNoun) r += KIND_BONUS
        if (word.isFiller) r -= KIND_BONUS
        return r
    }

    private fun base(list: BuiltInWordList?) = if (list?.commands == true) COMMANDS_BASE else 0.0

    /** The [max] best-ranked texts seen so far, each once, at its best rank. */
    private class Best(private val max: Int) {
        private val ranked = ArrayList<Pair<String, Double>>(max + 1)
        val isFull get() = ranked.size == max
        val worst get() = ranked.last().second
        val texts get() = ranked.map { it.first }

        fun offer(text: String, rank: Double) {
            if (max <= 0) return
            val seen = ranked.indexOfFirst { it.first == text }
            if (seen >= 0) {
                if (rank <= ranked[seen].second) return
                ranked.removeAt(seen)
            } else if (isFull && rank <= worst) {
                return
            }
            val at = ranked.indexOfFirst { rank > it.second }.takeIf { it >= 0 } ?: ranked.size
            ranked.add(at, text to rank)
            if (ranked.size > max) ranked.removeAt(ranked.lastIndex)
        }
    }

    private companion object {
        const val EXACT_BONUS = 1.5
        const val KIND_BONUS = 2.0
        /** The most a word gains over its base and score with nothing typed (its kind). */
        const val MAX_BONUS = KIND_BONUS
        /** About "from" or "back": a word the game or you just used is never buried. */
        const val NEAR_FLOOR = 6.0
        /**
         * Added to a command list's words: above any English word's score (the commonest,
         * "the", is 7.73), so a command beats an English word of the same kind.
         */
        const val COMMANDS_BASE = 8.0
    }
}
