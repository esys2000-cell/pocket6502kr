package com.pocket6502.words

import com.pocket6502.input.AppleKeyboardFamily

/** Where the word lists chosen for each keyboard family are kept (the app's settings; a fake in tests). */
interface WordListsStore {
    /** The lists chosen for [family]; null if never chosen. */
    fun wordLists(family: AppleKeyboardFamily): WordListChoice?

    fun setWordLists(family: AppleKeyboardFamily, choice: WordListChoice)
}

/**
 * The word lists WORDS suggests from, chosen for each keyboard family, like the
 * touchscreen profile. The one writer of that choice: each change is kept in the [store]
 * first, then shown in [words], so a save state of another machine (kept for its family
 * before the machine changes) is what that family shows once it does.
 */
class WordListSettings(private val store: WordListsStore, private val words: WordsInput) {

    /** The family shown now; null until the screen says ([showFamily]). */
    private var family: AppleKeyboardFamily? = null

    /** The lists on now (what a save state keeps). */
    val choice: WordListChoice get() = words.lists

    /** The machine's keyboard family, at start and whenever the machine changes: its lists. */
    fun showFamily(family: AppleKeyboardFamily) {
        this.family = family
        words.useLists(store.wordLists(family) ?: WordListChoice.DEFAULT)
    }

    /** The bar's book: [list] on or off for this family. */
    fun toggle(list: BuiltInWordList) {
        val family = family ?: return
        val next = words.lists.toggled(list)
        store.setWordLists(family, next)
        words.useLists(next)
    }

    /** A save state's lists, for the [family] it was made on (which may not be shown yet). */
    fun restore(choice: WordListChoice, family: AppleKeyboardFamily) {
        store.setWordLists(family, choice)
        if (family == this.family) words.useLists(choice)
    }
}
