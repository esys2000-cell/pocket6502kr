package com.rainbowdev.pocket.input

import android.content.Context
import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.settings.SettingsFiles
import com.rainbowdev.pocket.core.settings.save

/**
 * The input in use and the full keyboard's look, in the app's settings.
 *
 * | Setting | File | Key | Default |
 * |---|---|---|---|
 * | Input mode (INPUT: SPLIT / FULL / CONTROLLER / TOUCHSCREEN / WORDS) | input_system | input_mode | FULL |
 * | Full keyboard's keys hidden (keyboard button) | input_system | full_keyboard_hidden | on (hidden) |
 * | Keyboard pulled down: the input the button goes back to | input_system | full_return_mode | none |
 * | Full keyboard opacity | input_system | full_keyboard_opacity_percent | [FullKeyboardOpacity.DEFAULT] |
 * | SPLIT's and WORDS's letter layout (the layer key held) | input_system | strip_letter_layout | A–Z |
 */
class AppInputStore(context: Context) {
    private val input = SettingsFiles.open(context, SettingsFiles.INPUT)

    /**
     * The input last used (see [InputSelection]): SPLIT / FULL / CONTROLLER / TOUCHSCREEN,
     * whether FULL's keys are hidden, and where a pulled-down keyboard goes
     * back to. Nothing saved: [InputSelection.FIRST_LAUNCH] (FULL, keys
     * hidden). Unknown names read as their defaults.
     */
    var inputSelection: InputSelection
        get() = InputSelection.of(
            mode = InputSelection.parse(input.getString(INPUT_MODE, null))
                ?: InputSelection.FIRST_LAUNCH.mode,
            keysHidden = input.getBoolean(FULL_KEYBOARD_HIDDEN, InputSelection.FIRST_LAUNCH.keysHidden),
            returnMode = InputSelection.parse(input.getString(FULL_RETURN_MODE, null))
        )
        set(value) = input.save {
            putString(INPUT_MODE, value.mode.name)
            putBoolean(FULL_KEYBOARD_HIDDEN, value.keysHidden)
            val back = value.returnMode
            if (back == null) remove(FULL_RETURN_MODE) else putString(FULL_RETURN_MODE, back.name)
        }

    /**
     * Full keyboard opacity, 30–100 % ([FullKeyboardOpacity]). The old
     * 50 / 70 / 90 % index is converted by settings migration step 1.
     */
    var fullKeyboardOpacityPercent: Int
        get() = FullKeyboardOpacity.coerce(input.getInt(FULL_KEYBOARD_OPACITY, FullKeyboardOpacity.DEFAULT))
        set(value) = input.save { putInt(FULL_KEYBOARD_OPACITY, FullKeyboardOpacity.coerce(value)) }

    /** Where SPLIT's and WORDS's letters lie ([StripLetters]). Nothing saved, or a name no layout has: A–Z. */
    var letterLayout: LetterLayout
        get() = LetterLayout.entries.firstOrNull { it.name == input.getString(LETTER_LAYOUT, null) } ?: LetterLayout.ALPHABET
        set(value) = input.save { putString(LETTER_LAYOUT, value.name) }

    private companion object {
        // Changing a key loses that setting unless a migration step moves it.
        const val INPUT_MODE = "input_mode"
        const val FULL_KEYBOARD_HIDDEN = "full_keyboard_hidden"
        const val FULL_RETURN_MODE = "full_return_mode"
        const val FULL_KEYBOARD_OPACITY = "full_keyboard_opacity_percent"
        const val LETTER_LAYOUT = "strip_letter_layout"
    }
}
