package com.pocket6502.words

/**
 * What the line being built predicts, worked out once per change ([Predictor.predict]).
 *
 * @property words the best words for the word being spelled, best first (with nothing
 *   spelled: likely first or next words). The bar shows the first 3, the wheel them all.
 *   Empty when the word is spelled letter by letter.
 * @property spelled what the word being spelled becomes on SPACE or RETURN: the first of
 *   [words]; the exact letters if every press was exact; else its likeliest letters.
 * @property byLetter no word fits (or NEXT was pressed): [spelled] is a letter at a time.
 */
data class Prediction(val words: List<String>, val spelled: String, val byLetter: Boolean)

/**
 * Ranks the [vocabulary] for a [WordsLine]. Pure; the only place words are ranked, so the
 * bar, the wheel and what SPACE types always agree.
 *
 * @param exhaustive tests only: with nothing spelled, rank every word instead of stopping
 *   early (which relies on the list being commonest first).
 */
class Predictor(private val vocabulary: Vocabulary, internal val exhaustive: Boolean = false) {

    private val letters get() = vocabulary.english.letters

    fun predict(line: WordsLine, max: Int): Prediction {
        val typing = line.typing
        if (line.byLetter) return Prediction(emptyList(), letters.spell(typing), byLetter = true)
        val words = best(line, max)
        val spelled = when {
            typing.isEmpty() -> ""
            typing.all { it is WordKey.Exact } -> typing.joinToString("") { (it as WordKey.Exact).char.toString() }
            words.isNotEmpty() -> words.first()
            else -> return Prediction(emptyList(), letters.spell(typing), byLetter = true)
        }
        return Prediction(words, spelled, byLetter = false)
    }

    /**
     * NEXT: the last letter of the word as shown becomes the next likeliest on its key
     * (LetterWise), and the word is spelled letter by letter from now on.
     */
    fun next(line: WordsLine, shown: String): WordsLine {
        val group = when (val last = line.typing.lastOrNull() ?: return line) {
            is WordKey.Group -> last.index
            is WordKey.Exact -> Keypad.groupOf(last.char)
        }
        if (group < 0 || shown.length < line.typing.size) return line
        val letters = shown.take(line.typing.size).lowercase()
        val before = letters.dropLast(1)
        val order = this.letters.ranked(before, group)
        val then = order[(order.indexOf(letters.last()) + 1) % order.size]
        return line.copy(typing = (before + then).map { WordKey.Exact(it) }, byLetter = true)
    }

    private fun best(line: WordsLine, max: Int): List<String> {
        val typing = line.typing
        val prefix = Keypad.code(typing) ?: return emptyList()   // a digit among the letters
        val top = Best(max)
        fun offer(word: Word) {
            if (fitsExactLetters(word.text, typing)) top.offer(word.text, rank(word, typing.size, line.startsCommand))
        }
        if (prefix.isNotEmpty()) {
            vocabulary.withCode(prefix).forEach(::offer)
        } else {
            // Nothing spelled: every word fits. Commonest first, so stop once no later English
            // word can rank higher; near words can rank higher whatever their score.
            for (word in vocabulary.english.words) {
                if (!exhaustive && top.isFull && word.score + MAX_BONUS <= top.worst) break
                offer(word)
            }
            vocabulary.nearWords.forEach(::offer)
        }
        return top.texts
    }

    /** Letters held down (or fixed with NEXT) must be exactly those. */
    private fun fitsExactLetters(word: String, typing: List<WordKey>) =
        typing.withIndex().all { (i, key) -> key !is WordKey.Exact || word[i].equals(key.char, ignoreCase = true) }

    /**
     * English frequency, then: a word that ends here first (as on a phone keypad);
     * verbs and directions to start a command, nouns after; "the", "a"… last.
     * A near word (screen, yours) ranks at least as a common word.
     */
    private fun rank(word: Word, spelled: Int, startsCommand: Boolean): Double {
        var r = if (vocabulary.isNear(word.text)) maxOf(word.score, NEAR_FLOOR) else word.score
        if (spelled > 0 && word.text.length == spelled) r += EXACT_BONUS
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
        /** The most a word gains over its score with nothing spelled (its kind). */
        const val MAX_BONUS = KIND_BONUS
        /** About "from" or "back": a word the game or you just used is never buried. */
        const val NEAR_FLOOR = 6.0
    }
}
