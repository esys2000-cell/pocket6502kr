package com.pocket6502.words

import java.io.File

/** The real English list, loaded once for all the words tests. */
object English {
    val list: WordList by lazy { WordList.parse(File("src/debug/assets/word_lists/english.txt").readText()) }

    /** The big keys for [word], as the player would press them. */
    fun keys(word: String): List<WordKey> = word.map { WordKey.Group(Keypad.groupOf(it)) }

    fun line(word: String, done: List<String> = emptyList()) = WordsLine(done, keys(word))
}
