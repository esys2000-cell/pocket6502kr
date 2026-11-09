package com.rainbowdev.pocket.words

import java.io.File

/** The word lists the words tests load, each once: words' own from its assets, and the Orb's ([OrbWordLists]). */
object TestWordLists {
    private val loaded = HashMap<BuiltInWordList, WordList>()

    operator fun get(list: BuiltInWordList): WordList = synchronized(loaded) {
        loaded.getOrPut(list) { WordList.parse(OrbWordLists.text[list] ?: File("src/main/assets/${list.asset}").readText()) }
    }

    val english: WordList get() = this[BuiltInWordList.ENGLISH]

    /** [lists] loaded, as [Vocabulary] takes them. */
    fun on(vararg lists: BuiltInWordList) = lists.map { LoadedWordList(it, this[it]) }

    /** [word] typed key by key, after [done]. */
    fun line(word: String, done: List<String> = emptyList()) = word.fold(WordsLine(done), WordsLine::press)
}
