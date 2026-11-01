package com.pocket6502.words

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * INPUT → WORDS, the state of one screen: the line being built and what it predicts, the
 * words it draws on (English, the Apple's screen, yours), and what the keys and the
 * wheel show. The strips, the bar, the wheel and taps on the picture all act through it;
 * loading, saving and reading the screen are [WordsSession]'s.
 */
class WordsInput(startEnglish: WordList? = null) {

    /**
     * What the big keys of both strips show. The strips' layer key goes on to [next]:
     * letters → digits → symbols (BASIC's, DOS's) → letters.
     */
    enum class Layer {
        LETTERS, DIGITS, SYMBOLS;

        val next: Layer get() = entries[(ordinal + 1) % entries.size]
    }

    /** The English list; null while it loads (nothing is predicted yet). */
    var english by mutableStateOf(startEnglish)
        private set

    /** Words on the Apple's screen now and lately, newest first ([seeScreen]). */
    var screenWords by mutableStateOf<List<String>>(emptyList())
        private set

    /** The Apple's text screen had words when last read (there are words to tap on it). */
    var screenHasWords by mutableStateOf(false)
        private set

    /** Your own words, learnt from the commands you send. */
    var userWords by mutableStateOf(UserWords())
        private set

    var line by mutableStateOf(WordsLine())
        private set

    var layer by mutableStateOf(Layer.LETTERS)
        private set

    /** The big key held down to spell one letter (its letters fill that strip), or null. */
    var heldKey by mutableStateOf<Int?>(null)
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

    private val predictor by derivedStateOf {
        english?.let { Predictor(Vocabulary(it, screenWords, userWords.saved, userWords.hidden)) }
    }

    /** What the line predicts; null while the list loads. */
    val prediction by derivedStateOf { predictor?.predict(line, WHEEL_SIZE) }

    /** The bar's words. */
    val suggestions: List<String> get() = prediction?.words?.take(BAR_SIZE).orEmpty()

    /** The wheel's words (the bar's first); none while it is closed. */
    val wheelWords: List<String> get() = if (wheelOpen) prediction?.words.orEmpty() else emptyList()

    /** The bar's wheel button shows: more words than the bar holds, and the picture free to show them. */
    val wheelAvailable: Boolean get() = onPicture && (prediction?.words?.size ?: 0) > BAR_SIZE

    fun isSaved(word: String) = word in userWords.saved

    // --- What the words come from (WordsSession) ---

    fun useEnglish(list: WordList) { english = list }

    fun useUserWords(saved: UserWords) { userWords = saved }

    /** The words on the Apple's screen now; kept for the next [RECENT] words seen. */
    fun seeScreen(words: List<String>) {
        screenHasWords = words.isNotEmpty()
        if (words.isEmpty()) return
        val merged = (words + screenWords).distinct().take(RECENT)
        if (merged != screenWords) screenWords = merged
    }

    // --- Keys, bar, wheel, picture ---

    fun pressGroup(index: Int) = change(line.press(WordKey.Group(index)))

    /** A letter from a held big key, or a digit: typed exactly. */
    fun pressExact(char: Char) {
        heldKey = null
        change(line.press(WordKey.Exact(char)))
    }

    fun holdKey(group: Int) { if (running) heldKey = group }

    fun releaseKey() { heldKey = null }

    /** The layer key: letters → digits → symbols → letters. */
    fun nextLayer() {
        if (!running) return
        heldKey = null
        layer = layer.next
    }

    /** A word tapped in the bar, on the wheel or on the Apple's screen. */
    fun pick(word: String) = change(line.pick(word))

    /** SPACE: the spelled word goes in. */
    fun space() {
        val spelled = prediction?.spelled ?: return
        if (spelled.isNotEmpty()) change(line.pick(spelled))
    }

    fun delete() = change(line.delete())

    /** NEXT (spelling letter by letter): the last letter becomes the next likeliest. */
    fun next() {
        val predictor = predictor ?: return
        change(predictor.next(line, prediction?.spelled.orEmpty()))
    }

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
    fun forget(word: String) { if (running) userWords = userWords.forget(word) }

    /**
     * RETURN: the whole command to type, or null while the list loads or the machine
     * isn't running. The line empties, and its words the English list lacks count as
     * uses of your own words.
     */
    fun send(): String? {
        if (!running) return null
        val english = english ?: return null
        val command = line.command(prediction?.spelled ?: return null)
        val newWords = command.lowercase().split(' ').filter { UserWords.isWord(it) && it !in english }
        userWords = userWords.used(newWords)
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
        heldKey = null
        layer = Layer.LETTERS
    }

    /** The line's length as the Apple would get it now (the bar shows it). */
    val length: Int get() = line.command(prediction?.spelled.orEmpty()).length

    /**
     * Every edit of the line comes here.
     * - Nothing edits it while the list loads or the machine isn't running.
     * - Nothing can make it longer than [MAX_LENGTH] (shortening always works).
     * - The wheel helps with one word: it closes when a word goes in, the line empties,
     *   or the word is spelled letter by letter (no words).
     */
    private fun change(next: WordsLine) {
        if (english == null || !running) return
        val before = line
        val lengthBefore = length
        line = next
        if (length > MAX_LENGTH && length > lengthBefore) {
            line = before
            return
        }
        if (next.done != before.done || next.isEmpty || prediction?.byLetter == true) wheelOpen = false
    }

    companion object {
        const val BAR_SIZE = 3
        const val WHEEL_SIZE = 8
        /**
         * The longest line: the Apple's own line input (Applesoft, the Monitor) takes no
         * more ([com.pocket6502.input.PasteText.MAX_LINE_LENGTH]). Games with their own
         * input may stop sooner; they ignore the rest.
         */
        const val MAX_LENGTH = com.pocket6502.input.PasteText.MAX_LINE_LENGTH
        /** Screen words kept as suggestions: a few screens' worth. */
        const val RECENT = 300
    }
}
