package com.pocket6502.words

import android.content.res.AssetManager
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext

/** How often the Apple's screen is read for words to suggest. */
private const val READ_SCREEN_EVERY_MS = 1000L

/**
 * What [words] draws on, kept up while INPUT → WORDS is [active]:
 * - on first use, your saved words, then the English list (built off the main thread);
 * - your words saved again each time they change (a command sent, a word flicked away);
 * - while the machine is [running], the words on the Apple's screen, once a second;
 * - whether it's running and the picture is free for WORDS ([WordsInput.useMachine]).
 * Leaving WORDS clears the line.
 */
@Composable
fun WordsSession(
    words: WordsInput,
    active: Boolean,
    running: Boolean,
    pictureFree: Boolean,
    store: UserWordsStore,
    assets: AssetManager,
    readScreen: suspend () -> AppleTextScreen?
) {
    LaunchedEffect(words, running, pictureFree) { words.useMachine(running, pictureFree) }
    LaunchedEffect(words, active) {
        if (!active) {
            words.clear()
            return@LaunchedEffect
        }
        if (words.english == null) {
            words.useUserWords(withContext(Dispatchers.IO) { store.load() })
            withContext(Dispatchers.Default) { WordList.load(assets) }?.let(words::useEnglish)
        }
        // Loaded first, so only changes from here on are written.
        snapshotFlow { words.userWords }.drop(1).collect { saved ->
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
