package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.words.BuiltInWordList

/**
 * The Amiga's command word list for WORDS, written by hand: the Shell's
 * commands from Workbench 1.3 and 3.1, the disks and directories they name
 * (DF0:, RAM:, S:startup-sequence) and their keywords (ALL, TO, QUICK).
 */
object AmigaWordLists {
    val AMIGADOS = BuiltInWordList("amigados", "AMIGADOS", commands = true)

    val ALL = listOf(AMIGADOS)
}
