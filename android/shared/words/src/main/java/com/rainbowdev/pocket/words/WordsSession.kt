package com.rainbowdev.pocket.words

import android.content.res.AssetManager
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.TextGrid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How often the machine's screen is read for words to suggest. */
private const val READ_SCREEN_EVERY_MS = 1000L

/**
 * What [words] draws on, kept up:
 * - the word lists chosen for the machine's [keyboard] ([lists]), and the running
 *   machine's longest line ([lineLength]; as it was while nothing runs);
 * - while INPUT → WORDS is [active]: your saved words on first use, then each list that's
 *   on and not loaded yet (built off the main thread); your words saved again each time
 *   they change (a command sent, a word flicked away);
 * - while the machine is [running], the words on its screen, once a second;
 * - whether it's running and the picture is free for WORDS ([WordsInput.useMachine]).
 * Leaving WORDS clears the line.
 */
@Composable
fun WordsSession(
    words: WordsInput,
    lists: WordListSettings,
    keyboard: KeyboardLayout,
    lineLength: Int?,
    active: Boolean,
    running: Boolean,
    pictureFree: Boolean,
    store: UserWordsStore,
    assets: AssetManager,
    readScreen: suspend () -> TextGrid?
) {
    LaunchedEffect(lists, keyboard) { lists.showKeyboard(keyboard) }
    LaunchedEffect(words, lineLength) { lineLength?.let(words::useLineLength) }
    LaunchedEffect(words, running, pictureFree) { words.useMachine(running, pictureFree) }
    LaunchedEffect(words, active) {
        if (!active) {
            words.clear()
            return@LaunchedEffect
        }
        if (words.userWords == null) words.useUserWords(withContext(Dispatchers.IO) { store.load() })
        launch {
            snapshotFlow { words.missingLists }.collect { missing ->
                for (list in missing) {
                    val loaded = withContext(Dispatchers.Default) { WordList.load(assets, list) }
                    if (loaded == null) Log.w(TAG, "Couldn't load the word list ${list.asset}") else words.useList(list, loaded)
                }
            }
        }
        // Loaded first, so only changes from here on are written.
        snapshotFlow { words.userWords }.filterNotNull().drop(1).collect { saved ->
            withContext(Dispatchers.IO) {
                runCatching { store.save(saved) }.onFailure { Log.w(TAG, "Couldn't save your words", it) }
            }
        }
    }
    LaunchedEffect(words, active, running) {
        while (active && running) {
            readScreen()?.let { words.seeScreen(it.words()) }
            delay(READ_SCREEN_EVERY_MS)
        }
    }
}

private const val TAG = "WordsSession"
