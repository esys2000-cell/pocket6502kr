package com.pocket6502.words

import android.content.Context
import com.pocket6502.core.settings.SettingsFiles
import com.pocket6502.core.settings.save
import com.pocket6502.input.KeyboardLayout

/**
 * [WordListsStore] in the app's settings.
 *
 * | Setting | File | Key | Default |
 * |---|---|---|---|
 * | WORDS's word lists on ([WordListChoice]) | input_system | words_lists_<keyboard> | English only |
 */
class AppWordListsStore(context: Context) : WordListsStore {
    private val input = SettingsFiles.open(context, SettingsFiles.INPUT)

    override fun wordLists(keyboard: KeyboardLayout): String? =
        input.getString(SettingsFiles.keyboardKey(PREFIX, keyboard), null)

    override fun setWordLists(keyboard: KeyboardLayout, lists: String) =
        input.save { putString(SettingsFiles.keyboardKey(PREFIX, keyboard), lists) }

    private companion object {
        // Changing it loses the setting unless a migration step moves it.
        const val PREFIX = "words_lists_"
    }
}
