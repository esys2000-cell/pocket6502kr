package com.pocket6502.apple

import com.rainbowdev.pocket.words.BuiltInWordList

/** The Apple II's command word lists for WORDS, written by hand, in the book's order. */
object AppleWordLists {
    val APPLESOFT = BuiltInWordList("applesoft", "APPLESOFT BASIC", commands = true)
    val INTEGER = BuiltInWordList("integer", "INTEGER BASIC", commands = true)
    val DOS33 = BuiltInWordList("dos33", "DOS 3.3", commands = true)
    val PRODOS = BuiltInWordList("prodos", "PRODOS", commands = true)

    val ALL = listOf(APPLESOFT, INTEGER, DOS33, PRODOS)
}
