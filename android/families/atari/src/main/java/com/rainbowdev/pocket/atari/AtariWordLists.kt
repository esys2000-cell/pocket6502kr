package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.words.BuiltInWordList

/** The Atari's command word list for WORDS, written by hand. */
object AtariWordLists {
    val BASIC = BuiltInWordList("ataribasic", "ATARI BASIC", commands = true)

    val ALL = listOf(BASIC)
}
