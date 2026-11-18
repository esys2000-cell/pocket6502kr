package com.rainbowdev.pocket.words

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rainbowdev.pocket.core.StripLayer

/**
 * INPUT → WORDS, the state of one screen: the line being built and what it predicts, the
 * words it draws on (the word lists that are on, the machine's screen, yours), and what the
 * keys and the wheel show. The strips, the bar, the wheel and taps on the picture all act
 * through it; loading, saving and reading the screen are [WordsSession]'s, choosing the
 * lists [WordListSettings]'.
 */
class WordsInput {

    /** The word lists that are on ([useLists]). */
    var lists by mutableStateOf(WordListChoice.DEFAULT)
        private set

    /** The lists that are on and loaded; only those are kept. */
    private var loaded by mutableStateOf<Map<BuiltInWordList, WordList>>(emptyMap())

    /** Lists that are on but not loaded yet ([WordsSession] loads them). */
    val missingLists: Set<BuiltInWordList> by derivedStateOf { lists.on - loaded.keys }

    /** Words on the machine's screen now and lately, newest first ([seeScreen]). */
    var screenWords by mutableStateOf<List<String>>(emptyList())
        private set

    /** The machine's text screen had words when last read (there are words to tap on it). */
    var screenHasWords by mutableStateOf(false)
        private set

    /** Your own words, learnt from the commands you send; null until loaded. */
    var userWords by mutableStateOf<UserWords?>(null)
        private set

    var line by mutableStateOf(WordsLine())
        private set

    /** What the keys of both strips show: letters, digits and symbols, or the rest and CAPS. */
    var layer by mutableStateOf(StripLayer.LETTERS)
        private set

    /** The word wheel is open over the picture (its button is in the bar). */
    var wheelOpen by mutableStateOf(false)
        private set

    /**
     * The machine is running. Only then do the keys and words type: before, nothing could
     * be sent, so the strips and bar are dimmed and do nothing ([useMachine]).
     */
    var running by mutableStateOf(false)
        private set

    /**
     * The picture is free for WORDS: the machine is running and nothing of the app's is
     * on it (a paste's cancel button). Taps on screen words and the wheel work only then.
     */
    var onPicture by mutableStateOf(false)
        private set

    /** Everything to suggest from; null while your words or a list that's on still load. */
    private val vocabulary by derivedStateOf {
        val yours = userWords
        if (yours == null || missingLists.isNotEmpty()) {
            null
        } else {
            Vocabulary(lists.inOrder.map { LoadedWordList(it, loaded.getValue(it)) }, screenWords, yours.saved, yours.hidden)
        }
    }

    private val predictor by derivedStateOf { vocabulary?.let(::Predictor) }

    /** The words the line may go on with, best first; null while loading. */
    val predicted by derivedStateOf { predictor?.predict(line, WHEEL_SIZE) }

    /** The bar's words. */
    val suggestions: List<String> get() = predicted?.take(BAR_SIZE).orEmpty()

    /** The wheel's words (the bar's first); none while it is closed. */
    val wheelWords: List<String> get() = if (wheelOpen) predicted.orEmpty() else emptyList()

    /** The bar's wheel button shows: more words than the bar holds, and the picture free to show them. */
    val wheelAvailable: Boolean get() = onPicture && (predicted?.size ?: 0) > BAR_SIZE

    fun isSaved(word: String) = userWords?.saved?.contains(word) == true

    // --- What the words come from (WordsSession, WordListSettings) ---

    /** [choice] is on now; lists switched off are let go (only lists that are on are kept). */
    fun useLists(choice: WordListChoice) {
        lists = choice
        loaded = loaded.filterKeys { it in choice }
    }

    /** [list] has loaded as [words]; dropped if it was switched off meanwhile. */
    fun useList(list: BuiltInWordList, words: WordList) {
        if (list in lists) loaded = loaded + (list to words)
    }

    fun useUserWords(saved: UserWords) { userWords = saved }

    /**
     * The longest line: the machine's own line input takes no more (the running
     * machine's [com.rainbowdev.pocket.core.PasteEncoder.maxLineLength]). Games with their own input
     * may stop sooner; they ignore the rest. No limit until [WordsSession] says.
     */
    private var maxLength = Int.MAX_VALUE

    fun useLineLength(max: Int) { maxLength = max }

    /** The words on the machine's screen now; kept for the next [RECENT] words seen. */
    fun seeScreen(words: List<String>) {
        screenHasWords = words.isNotEmpty()
        if (words.isEmpty()) return
        val merged = (words + screenWords).distinct().take(RECENT)
        if (merged != screenWords) screenWords = merged
    }

    // --- Keys, bar, wheel, picture ---

    /** A key: its letter, digit or symbol, typed exactly. */
    fun press(char: Char) = change(line.press(char))

    /** The layer key: letters → digits and symbols → the rarer symbols and CAPS → letters. */
    fun nextLayer() {
        if (!running) return
        layer = layer.next
    }

    /** A word tapped in the bar, on the wheel or on the machine's screen. */
    fun pick(word: String) = change(line.pick(word))

    /** SPACE: the word as typed goes in. */
    fun space() {
        if (line.typing.isNotEmpty()) change(line.pick(line.typing))
    }

    fun delete() = change(line.delete())

    fun toggleWheel() { if (wheelAvailable) wheelOpen = !wheelOpen }

    fun closeWheel() { wheelOpen = false }

    /**
     * The machine started or stopped ([running]); [pictureFree]: nothing of the app's is
     * over the picture. [WordsSession] keeps this up. Stopping clears the line (it was
     * for the program that was running); an open wheel closes when the picture isn't free.
     */
    fun useMachine(running: Boolean, pictureFree: Boolean) {
        if (this.running && !running) clear()
        this.running = running
        onPicture = running && pictureFree
        if (!onPicture) wheelOpen = false
    }

    /** Flicked away: no longer suggested, not even from the screen, until sent again. */
    fun forget(word: String) {
        val yours = userWords
        if (running && yours != null) userWords = yours.forget(word)
    }

    /**
     * RETURN: the whole command to type, or null while loading or the machine isn't
     * running. The line empties, and its words none of the lists that are on has count
     * as uses of your own words.
     */
    fun send(): String? {
        if (!running) return null
        val vocabulary = vocabulary ?: return null
        val yours = userWords ?: return null
        val command = line.command
        val newWords = command.split(' ').filter { UserWords.isWord(it) && !vocabulary.knows(it) }
        userWords = yours.used(newWords)
        clear()
        sentAny = true
        return command
    }

    /** A command has been sent (in this run of the app). */
    var sentAny by mutableStateOf(false)
        private set

    /** RETURN done, or leaving WORDS: an empty line, letters on the keys. */
    fun clear() {
        line = WordsLine()
        wheelOpen = false
        layer = StripLayer.LETTERS
    }

    /** The line's length as the machine would get it now (the bar shows it). */
    val length: Int get() = line.command.length

    /**
     * Every edit of the line comes here.
     * - Nothing edits it while loading or the machine isn't running.
     * - Nothing can make it longer than [maxLength] (shortening always works).
     * - The wheel helps with one word: it closes when a word goes in, the line empties,
     *   or no word starts with what's typed.
     */
    private fun change(next: WordsLine) {
        if (vocabulary == null || !running) return
        val before = line
        val lengthBefore = length
        line = next
        if (length > maxLength && length > lengthBefore) {
            line = before
            return
        }
        if (next.done != before.done || next.isEmpty || predicted.isNullOrEmpty()) wheelOpen = false
    }

    companion object {
        const val BAR_SIZE = 3
        const val WHEEL_SIZE = 8
        /** Screen words kept as suggestions: a few screens' worth. */
        const val RECENT = 300
    }
}
