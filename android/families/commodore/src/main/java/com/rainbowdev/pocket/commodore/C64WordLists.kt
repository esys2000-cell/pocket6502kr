package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.words.BuiltInWordList

/** The C64's command word list for WORDS, written by hand. */
object C64WordLists {
    val BASIC = BuiltInWordList("c64basic", "C64 BASIC", commands = true)

    val ALL = listOf(BASIC)
}
