package com.pocket6502.words

/**
 * Which letter of a big key comes next in English, from the 1–2 letters before it
 * (LetterWise: MacKenzie et al., UIST 2001). Counted over the list's words, each word
 * once, so names and rare words spell as well as common ones.
 */
class LetterModel(words: List<Word>) {
    private val counts = HashMap<String, IntArray>()

    init {
        for (w in words) {
            var before = START
            for (c in w.text) {
                val i = c - 'a'
                if (i !in 0..25) break
                count(before.takeLast(2), i)
                count(before.takeLast(1), i)
                before += c
            }
        }
    }

    private fun count(context: String, letter: Int) {
        counts.getOrPut(context) { IntArray(26) }[letter]++
    }

    /**
     * The letters of big key [group], likeliest first after [before] (the word so far).
     * Backs off to one letter of context when two have seen too little.
     */
    fun ranked(before: String, group: Int): List<Char> {
        val letters = Keypad.GROUPS[group].lowercase().toList()
        val full = START + before.lowercase()
        for (context in listOf(full.takeLast(2), full.takeLast(1))) {
            val row = counts[context] ?: continue
            if (letters.sumOf { row[it - 'a'] } < ENOUGH) continue
            return letters.sortedByDescending { row[it - 'a'] }
        }
        return letters
    }

    /** The likeliest letter for each press in turn; exact keys are kept as they are. */
    fun spell(keys: List<WordKey>): String = buildString {
        for (key in keys) when (key) {
            is WordKey.Exact -> append(key.char.lowercaseChar())
            is WordKey.Group -> append(ranked(toString(), key.index).first())
        }
    }

    private companion object {
        /** Marks the start of a word: "^t" is a T that begins one. */
        const val START = "^"
        const val ENOUGH = 20
    }
}
