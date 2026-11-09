package com.rainbowdev.pocket.words

import java.io.File

/**
 * Your own words (INPUT → WORDS): words you sent that none of the word lists that are on
 * has (game words, names). Learnt only from what you send, never from what the game says,
 * so every game works the same way.
 *
 * Each command sent counts one use of each such word; a word with uses is [saved] and
 * suggested. Flicked away it is [hidden]: kept with no uses, so the game's echo of it on
 * the screen doesn't bring it back; sending it again does. At most [MAX] words are kept;
 * the least used (hidden first), then the oldest, go first.
 *
 * Immutable; [uses] keeps the order words were last used in, oldest first.
 */
class UserWords private constructor(private val uses: LinkedHashMap<String, Int>) {

    constructor() : this(LinkedHashMap())

    val saved: Set<String> = uses.filterValues { it > 0 }.keys

    val hidden: Set<String> = uses.filterValues { it == 0 }.keys

    val size get() = uses.size

    fun count(word: String) = uses[word] ?: 0

    /** One more use of each of [words] (one command). */
    fun used(words: Collection<String>): UserWords = words.distinct().fold(this) { u, w -> u.withCount(w, u.count(w) + 1) }

    fun used(word: String) = used(listOf(word))

    /** Flicked away. */
    fun forget(word: String): UserWords = if (word in saved) withCount(word, 0) else this

    private fun withCount(word: String, times: Int): UserWords {
        val next = LinkedHashMap(uses)
        next.remove(word)
        next[word] = times
        while (next.size > MAX) next.remove(next.entries.minBy { it.value }.key)   // the first (oldest) of the least used
        return UserWords(next)
    }

    /** One word per line, oldest first: `word<TAB>uses` (0: hidden). */
    fun serialize(): String = uses.entries.joinToString("") { (w, n) -> "$w\t$n\n" }

    companion object {
        const val MAX = 500
        private val WORD = Regex("[a-z]{2,}")

        /** A word worth keeping: 2+ lower-case letters, nothing else. */
        fun isWord(text: String) = WORD.matches(text)

        /** Malformed lines are skipped. */
        fun parse(text: String): UserWords {
            val uses = LinkedHashMap<String, Int>()
            for (line in text.lineSequence()) {
                val cols = line.split('\t')
                val n = cols.getOrNull(1)?.toIntOrNull() ?: continue
                if (isWord(cols[0]) && n >= 0) uses[cols[0]] = n
            }
            return UserWords(uses)
        }
    }
}

/** Where [UserWords] are kept: one small text file in the app's own files. Blocking: call off the main thread. */
class UserWordsStore(private val file: File) {

    /** Nothing saved yet, or unreadable: no words. */
    fun load(): UserWords = runCatching { UserWords.parse(file.readText()) }.getOrDefault(UserWords())

    /** Written to a new file, then renamed over the old one, so a crash never leaves half a list. */
    fun save(words: UserWords) {
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(words.serialize())
        check(temp.renameTo(file)) { "Couldn't save $file" }
    }

    companion object {
        fun inAppFiles(filesDir: File) = UserWordsStore(File(filesDir, "words/user_words.txt"))
    }
}
