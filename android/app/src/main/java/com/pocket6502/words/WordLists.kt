package com.pocket6502.words

/**
 * The word lists shipped with the app (`assets/word_lists/<key>.txt`) that WORDS can
 * suggest from, in the order the menu shows them. English is built by
 * `tools/words/build_word_lists.py`; the Apple II command lists are written by hand.
 *
 * @property key saved (settings, save states) and the asset's name: never change one.
 * @property label in the menu.
 * @property commands Apple II commands: while on, its words rank above English ones.
 */
enum class BuiltInWordList(val key: String, val label: String, val commands: Boolean) {
    ENGLISH("english", "ENGLISH", commands = false),
    APPLESOFT("applesoft", "APPLESOFT BASIC", commands = true),
    INTEGER("integer", "INTEGER BASIC", commands = true),
    DOS33("dos33", "DOS 3.3", commands = true),
    PRODOS("prodos", "PRODOS", commands = true);

    val asset: String get() = "word_lists/$key.txt"

    companion object {
        fun fromKey(key: String): BuiltInWordList? = entries.firstOrNull { it.key == key }
    }
}

/**
 * Which [BuiltInWordList]s are on (the WORDS bar's book): any of them, English too, or none
 * (then only the screen's words and yours are suggested). Kept for each keyboard family
 * and in save states, as [serialize]d. Immutable.
 */
data class WordListChoice(val on: Set<BuiltInWordList>) {

    operator fun contains(list: BuiltInWordList) = list in on

    fun toggled(list: BuiltInWordList) = WordListChoice(if (list in on) on - list else on + list)

    /** The lists that are on, in menu order. */
    val inOrder: List<BuiltInWordList> get() = BuiltInWordList.entries.filter { it in on }

    /** The keys of the lists on, in menu order: `english,applesoft`; empty for none. */
    fun serialize(): String = inOrder.joinToString(",") { it.key }

    companion object {
        /** Before anything is chosen: English only. */
        val DEFAULT = WordListChoice(setOf(BuiltInWordList.ENGLISH))

        /** Back from [serialize]; keys this version doesn't know are skipped. */
        fun parse(text: String) = WordListChoice(
            text.split(',').mapNotNull { BuiltInWordList.fromKey(it.trim()) }.toSet()
        )
    }
}
