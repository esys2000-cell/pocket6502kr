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
 * before the machine changes) is what that keyboard shows once it does. [catalogOf]: the
 * lists a keyboard's machines have; a list of another machine's, kept or saved, is dropped.
 */
class WordListSettings(
    private val store: WordListsStore,
    private val words: WordsInput,
    private val catalogOf: (KeyboardLayout) -> WordListCatalog
) {

    /** The keyboard shown now; null until the screen says ([showKeyboard]). */
    private var keyboard: KeyboardLayout? = null

    /** The lists on now (what a save state keeps). */
    val choice: WordListChoice get() = words.lists

    /** The book's lists for [keyboard]: English, then its machines' own. */
    fun lists(keyboard: KeyboardLayout): List<BuiltInWordList> = catalogOf(keyboard).lists

    /** The machine's keyboard, at start and whenever the machine changes: its lists. */
    fun showKeyboard(keyboard: KeyboardLayout) {
        this.keyboard = keyboard
        words.useLists(store.wordLists(keyboard)?.let(catalogOf(keyboard)::parse) ?: WordListChoice.DEFAULT)
    }

    /** The bar's book: [list] on or off for this keyboard. */
    fun toggle(list: BuiltInWordList) {
        val keyboard = keyboard ?: return
        val next = catalogOf(keyboard).toggled(words.lists, list)
        store.setWordLists(keyboard, next.serialize())
        words.useLists(next)
    }

    /** A save state's lists ([saved]), for the [keyboard] it was made on (which may not be shown yet). */
    fun restore(saved: String, keyboard: KeyboardLayout) {
        val choice = catalogOf(keyboard).parse(saved)
        store.setWordLists(keyboard, choice.serialize())
        if (keyboard.id == this.keyboard?.id) words.useLists(choice)
    }
}
