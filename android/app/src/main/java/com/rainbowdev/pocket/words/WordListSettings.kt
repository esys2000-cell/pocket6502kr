package com.rainbowdev.pocket.words

import com.rainbowdev.pocket.core.KeyboardLayout

/**
 * Where the word lists chosen for each keyboard are kept (the app's settings; a fake in
 * tests), as [WordListChoice.serialize] gives them.
 */
interface WordListsStore {
    /** The lists chosen for [keyboard]; null if never chosen. */
    fun wordLists(keyboard: KeyboardLayout): String?

    fun setWordLists(keyboard: KeyboardLayout, lists: String)
}

/**
 * The word lists WORDS suggests from, chosen for each keyboard, like the touchscreen
 * profile. The one writer of that choice: each change is kept in the [store] first,
 * then shown in [words], so a save state of another machine (kept for its keyboard
 * before the machine changes) is what that keyboard shows once it does. [catalog]: the
 * lists there are.
 */
class WordListSettings(private val store: WordListsStore, private val words: WordsInput, val catalog: WordListCatalog) {

    /** The keyboard shown now; null until the screen says ([showKeyboard]). */
    private var keyboard: KeyboardLayout? = null

    /** The lists on now (what a save state keeps). */
    val choice: WordListChoice get() = words.lists

    /** The machine's keyboard, at start and whenever the machine changes: its lists. */
    fun showKeyboard(keyboard: KeyboardLayout) {
        this.keyboard = keyboard
        words.useLists(store.wordLists(keyboard)?.let(catalog::parse) ?: WordListChoice.DEFAULT)
    }

    /** The bar's book: [list] on or off for this keyboard. */
    fun toggle(list: BuiltInWordList) {
        val keyboard = keyboard ?: return
        val next = catalog.toggled(words.lists, list)
        store.setWordLists(keyboard, next.serialize())
        words.useLists(next)
    }

    /** A save state's lists ([saved]), for the [keyboard] it was made on (which may not be shown yet). */
    fun restore(saved: String, keyboard: KeyboardLayout) {
        val choice = catalog.parse(saved)
        store.setWordLists(keyboard, choice.serialize())
        if (keyboard.id == this.keyboard?.id) words.useLists(choice)
    }
}
