package com.rainbowdev.pocket.words

/**
 * A word list shipped with the app (`assets/word_lists/<key>.txt`) that WORDS can
 * suggest from. English is shared, built by `tools/words/build_word_lists.py`; a
 * family adds its machines' command lists ([com.rainbowdev.pocket.ui.MachineFamily.wordLists]).
 *
 * @property key saved (settings, save states) and the asset's name: never change one.
 * @property label in the menu.
 * @property commands a machine's commands: while on, its words rank above English ones.
 */
data class BuiltInWordList(val key: String, val label: String, val commands: Boolean) {
    val asset: String get() = "word_lists/$key.txt"

    companion object {
        val ENGLISH = BuiltInWordList("english", "ENGLISH", commands = false)
    }
}

/** The word lists an app has, in the book's order: English, then its family's. */
class WordListCatalog(familyLists: List<BuiltInWordList>) {
    val lists: List<BuiltInWordList> = listOf(BuiltInWordList.ENGLISH) + familyLists

    /** [choice] with [list] switched, in the book's order. */
    fun toggled(choice: WordListChoice, list: BuiltInWordList) =
        WordListChoice(lists.filter { (it in choice) != (it == list) }.toSet())

    /** Back from [WordListChoice.serialize], in the book's order; keys of no list here are skipped. */
    fun parse(text: String): WordListChoice {
        val keys = text.split(',').map { it.trim() }.toSet()
        return WordListChoice(lists.filter { it.key in keys }.toSet())
    }
}

/**
 * Which [BuiltInWordList]s are on (the WORDS bar's book): any of them, English too, or none
 * (then only the screen's words and yours are suggested). Kept for each keyboard family
 * and in save states, as [serialize]d. Immutable; [WordListCatalog] makes them in the
 * book's order.
 */
data class WordListChoice(val on: Set<BuiltInWordList>) {

    operator fun contains(list: BuiltInWordList) = list in on

    /** The lists that are on, in [on]'s order. */
    val inOrder: List<BuiltInWordList> get() = on.toList()

    /** The keys of the lists on, in [on]'s order: `english,applesoft`; empty for none. */
    fun serialize(): String = inOrder.joinToString(",") { it.key }

    companion object {
        /** Before anything is chosen: English only. */
        val DEFAULT = WordListChoice(setOf(BuiltInWordList.ENGLISH))
    }
}
