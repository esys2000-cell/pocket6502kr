package com.pocket6502.words

import java.io.File

/** The real English list, loaded once for all the words tests. */
object English {
    val list: WordList by lazy { WordList.parse(File("src/debug/assets/word_lists/english.txt").readText()) }

    /** [word] typed key by key, after [done]. */
    fun line(word: String, done: List<String> = emptyList()) = word.fold(WordsLine(done), WordsLine::press)
}
