package com.rainbowdev.pocket.words

/**
 * The Orb's command lists, BASIC, DOS and its assembler's, as a family's
 * are: best first, some entries with symbols, and one word ("call") in two.
 */
object OrbWordLists {
    val BASIC = BuiltInWordList("orb_basic", "ORB BASIC", commands = true)
    val DOS = BuiltInWordList("orb_dos", "ORB DOS", commands = true)
    val ASSEMBLER = BuiltInWordList("orb_assembler", "ORB ASSEMBLER", commands = true)

    val ALL = listOf(BASIC, DOS, ASSEMBLER)

    /** Each list's file, as [WordList.parse] reads it. */
    val text = mapOf(
        BASIC to lines("run", "list", "print", "pr#6", "pr#3", "pr#1", "call", "call -151", "hcolor=", "goto", "c600g"),
        DOS to lines("catalog", "run", "load", "save", "lock", "call", "delete"),
        ASSEMBLER to lines("lda", "sta", "jmp", "jsr", "rts")
    )

    private fun lines(vararg words: String) =
        words.withIndex().joinToString("\n") { (i, word) -> "$word\t${"%.2f".format(1.0 - i * 0.02)}\tv" }
}
