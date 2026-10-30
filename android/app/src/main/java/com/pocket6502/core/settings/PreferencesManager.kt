package com.pocket6502.core.settings

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.pocket6502.core.AppleModel
import com.pocket6502.core.InputSelection
import com.pocket6502.core.MachineSettingsStore
import com.pocket6502.core.Pocket6502Constants
import com.pocket6502.core.SessionOnStart
import com.pocket6502.core.ShaderCatalog
import com.pocket6502.core.VideoMode
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.FullKeyboardOpacity
import com.pocket6502.input.KeyboardCameraConfig
import com.pocket6502.input.TouchHaptics

/**
 * Every user setting the app saves, in one place. Nothing else reads or
 * writes these settings files; when a release changes how one is saved, add
 * a step to [SettingsMigrationSteps] (SETTINGS_MIGRATIONS_DESIGN.md).
 *
 * Not here on purpose: the save-state list (`game_bookmarks`, in
 * GameBookmarkManager) is stored data, not a setting; custom profile and
 * keyboard layout files carry their own `schemaVersion`.
 *
 * | Setting | File | Key | Default |
 * |---|---|---|---|
 * | Apple model | input_system | apple_model | [AppleModel.DEFAULT] |
 * | Video mode | input_system | video_mode | [VideoMode.DEFAULT] |
 * | Shader | input_system | video_shader | OFF |
 * | Shader sliders | input_system | shader.<shader>.<setting> | each setting's own |
 * | Full keyboard opacity | input_system | full_keyboard_opacity_percent | [FullKeyboardOpacity.DEFAULT] |
 * | Input mode (INPUT: SPLIT / FULL / CONTROLLER / TOUCHSCREEN) | input_system | input_mode | FULL |
 * | Full keyboard's keys hidden (keyboard button) | input_system | full_keyboard_hidden | on (hidden) |
 * | Keyboard pulled down: the input the button goes back to | input_system | full_return_mode | none |
 * | Viewport size | input_system | game_viewport_scale | 1 (100 %) |
 * | Viewport keyboard layout | input_system | viewport_keyboard_layout_id_<family> | none |
 * | Keyboard strip zoom/scroll | input_system | <strip>_scale, _horizontal_fraction, _vertical_position, _locked | 1, left 0 / right 1, 0.5, locked |
 * | Active custom profile | input_system | custom_active_profile_<family> | none |
 * | Haptics on | input_system | haptics_enabled | off |
 * | Haptic strength | input_system | haptic_strength_percent | [TouchHaptics.DEFAULT_STRENGTH_PERCENT] |
 * | Haptic length | input_system | haptic_length_ms | [TouchHaptics.DEFAULT_LENGTH_MS] |
 * | Controllers already asked about (each is asked about once) | input_system | controllers_asked | none |
 * | HELP → HINTS on (off for users from before hints: migration step 3) | input_system | hints_enabled | on |
 * | Hints already shown ([com.pocket6502.hints.HintId.key]) | input_system | hints_seen | none |
 * | Speed | emulator_settings | speed_percent | [Pocket6502Constants.DEFAULT_SPEED_PERCENT] |
 * | Mute | emulator_settings | audio_muted | off |
 * | Speaker volume | emulator_settings | speaker_volume_percent | [Pocket6502Constants.DEFAULT_VOLUME_PERCENT] |
 * | Mockingboard volume | emulator_settings | mockingboard_volume_percent | [Pocket6502Constants.DEFAULT_VOLUME_PERCENT] |
 * | Last session on start (GAME → AUTOSAVE SESSION) | emulator_settings | session_on_start | [SessionOnStart.DEFAULT] |
 * | Disk folder | disk_library | disk_folder_uri | none |
 * | ROM folder | rom_library | rom_folder_uri | none |
 *
 * Getters also tidy what they read (clamp to range, unknown → default), so a
 * bad saved value never breaks the app.
 */
class PreferencesManager(context: Context) : MachineSettingsStore {

    /** Settings file names. Changing one loses everything saved in it. */
    private object Files {
        const val INPUT = "input_system"
        const val EMULATOR = "emulator_settings"
        const val DISK = "disk_library"
        const val ROM = "rom_library"
    }

    /** Key names. Changing one loses that setting unless a migration step moves it. */
    private object Keys {
        // input_system
        const val APPLE_MODEL = "apple_model"
        const val VIDEO_MODE = "video_mode"
        const val VIDEO_SHADER = "video_shader"
        const val SHADER_SETTING_PREFIX = "shader."
        const val FULL_KEYBOARD_OPACITY = "full_keyboard_opacity_percent"
        const val INPUT_MODE = "input_mode"
        const val FULL_KEYBOARD_HIDDEN = "full_keyboard_hidden"
        const val FULL_RETURN_MODE = "full_return_mode"
        const val VIEWPORT_SCALE = "game_viewport_scale"
        const val VIEWPORT_LAYOUT_PREFIX = "viewport_keyboard_layout_id_"
        const val CAMERA_SCALE = "_scale"
        const val CAMERA_HORIZONTAL = "_horizontal_fraction"
        const val CAMERA_VERTICAL = "_vertical_position"
        const val CAMERA_LOCKED = "_locked"
        const val ACTIVE_PROFILE_PREFIX = "custom_active_profile_"
        const val HAPTICS_ENABLED = "haptics_enabled"
        const val HAPTIC_STRENGTH = "haptic_strength_percent"
        const val HAPTIC_LENGTH = "haptic_length_ms"
        const val CONTROLLERS_ASKED = "controllers_asked"
        const val HINTS_ENABLED = "hints_enabled"
        const val HINTS_SEEN = "hints_seen"

        // emulator_settings
        const val SPEED = "speed_percent"
        const val AUDIO_MUTED = "audio_muted"
        const val SPEAKER_VOLUME = "speaker_volume_percent"
        const val MOCKINGBOARD_VOLUME = "mockingboard_volume_percent"
        const val SESSION_ON_START = "session_on_start"

        // disk_library
        const val DISK_FOLDER = "disk_folder_uri"

        // rom_library
        const val ROM_FOLDER = "rom_folder_uri"

        fun family(prefix: String, family: AppleKeyboardFamily) = prefix + family.name.lowercase()
    }

    private val inputPrefs = context.getSharedPreferences(Files.INPUT, Context.MODE_PRIVATE)
    private val systemPrefs = context.getSharedPreferences(Files.EMULATOR, Context.MODE_PRIVATE)
    private val diskPrefs = context.getSharedPreferences(Files.DISK, Context.MODE_PRIVATE)
    private val romPrefs = context.getSharedPreferences(Files.ROM, Context.MODE_PRIVATE)

    private fun SharedPreferences.save(change: SharedPreferences.Editor.() -> Unit) =
        edit().apply(change).apply()

    // --- Machine and video ---

    var appleModelId: Int
        get() = inputPrefs.getInt(Keys.APPLE_MODEL, AppleModel.DEFAULT.nativeId)
        set(value) = inputPrefs.save { putInt(Keys.APPLE_MODEL, value) }

    override var videoModeIndex: Int
        get() = inputPrefs.getInt(Keys.VIDEO_MODE, VideoMode.DEFAULT.nativeIndex)
        set(value) = inputPrefs.save { putInt(Keys.VIDEO_MODE, value) }

    /** Shader catalogue id; unknown ids (e.g. from a newer version) read as OFF. */
    var videoShaderId: String
        get() = ShaderCatalog.byIdOrOff(inputPrefs.getString(Keys.VIDEO_SHADER, null)).id
        set(value) = inputPrefs.save { putString(Keys.VIDEO_SHADER, value) }

    /** Every shader setting's slider value in percent, keyed by [ShaderCatalog.settingKey]. */
    fun shaderSettingPercents(): Map<String, Int> = buildMap {
        for (spec in ShaderCatalog.all) for (setting in spec.settings) {
            val key = ShaderCatalog.settingKey(spec, setting)
            put(
                key,
                inputPrefs.getInt(Keys.SHADER_SETTING_PREFIX + key, setting.defaultPercent)
                    .coerceIn(Pocket6502Constants.PERCENT_RANGE)
            )
        }
    }

    fun setShaderSettingPercent(key: String, percent: Int) {
        inputPrefs.save {
            putInt(Keys.SHADER_SETTING_PREFIX + key, percent.coerceIn(Pocket6502Constants.PERCENT_RANGE))
        }
    }

    // --- Keyboards and controls ---

    /**
     * Full keyboard opacity, 30–100 % ([FullKeyboardOpacity]). The old
     * 50 / 70 / 90 % index is converted by settings migration step 1.
     */
    var fullKeyboardOpacityPercent: Int
        get() = FullKeyboardOpacity.coerce(inputPrefs.getInt(Keys.FULL_KEYBOARD_OPACITY, FullKeyboardOpacity.DEFAULT))
        set(value) = inputPrefs.save { putInt(Keys.FULL_KEYBOARD_OPACITY, FullKeyboardOpacity.coerce(value)) }

    /** The controllers ([com.pocket6502.custominput.ConnectedPad.identity]) the "Controller found" dialog has asked about. */
    var controllersAsked: Set<String>
        get() = inputPrefs.getStringSet(Keys.CONTROLLERS_ASKED, null)?.toSet().orEmpty()
        set(value) = inputPrefs.save { putStringSet(Keys.CONTROLLERS_ASKED, value.toSet()) }

    // --- Hints (HELP → HINTS) ---

    /** On for new installs; settings migration step 3 turns it off for users from before hints. */
    var hintsEnabled: Boolean
        get() = inputPrefs.getBoolean(Keys.HINTS_ENABLED, true)
        set(value) = inputPrefs.save { putBoolean(Keys.HINTS_ENABLED, value) }

    /** The hints already shown, each shown once ([com.pocket6502.hints.HintId.key]). */
    var hintsSeen: Set<String>
        get() = inputPrefs.getStringSet(Keys.HINTS_SEEN, null)?.toSet().orEmpty()
        set(value) = inputPrefs.save { putStringSet(Keys.HINTS_SEEN, value.toSet()) }

    /**
     * The input last used (see [InputSelection]): SPLIT / FULL / CONTROLLER / TOUCHSCREEN,
     * whether FULL's keys are hidden, and where a pulled-down keyboard goes
     * back to. Nothing saved: [InputSelection.FIRST_LAUNCH] (FULL, keys
     * hidden). Unknown names read as their defaults.
     */
    var inputSelection: InputSelection
        get() = InputSelection.of(
            mode = InputSelection.parse(inputPrefs.getString(Keys.INPUT_MODE, null))
                ?: InputSelection.FIRST_LAUNCH.mode,
            keysHidden = inputPrefs.getBoolean(Keys.FULL_KEYBOARD_HIDDEN, InputSelection.FIRST_LAUNCH.keysHidden),
            returnMode = InputSelection.parse(inputPrefs.getString(Keys.FULL_RETURN_MODE, null))
        )
        set(value) = inputPrefs.save {
            putString(Keys.INPUT_MODE, value.mode.name)
            putBoolean(Keys.FULL_KEYBOARD_HIDDEN, value.keysHidden)
            val back = value.returnMode
            if (back == null) remove(Keys.FULL_RETURN_MODE) else putString(Keys.FULL_RETURN_MODE, back.name)
        }

    var gameViewportScale: Float
        get() = inputPrefs.getFloat(Keys.VIEWPORT_SCALE, 1f).coerceIn(Pocket6502Constants.VIEWPORT_SCALE_RANGE)
        set(value) = inputPrefs.save { putFloat(Keys.VIEWPORT_SCALE, value) }

    fun viewportKeyboardLayoutId(family: AppleKeyboardFamily): String? =
        inputPrefs.getString(Keys.family(Keys.VIEWPORT_LAYOUT_PREFIX, family), null)

    fun setViewportKeyboardLayoutId(family: AppleKeyboardFamily, id: String) {
        inputPrefs.save { putString(Keys.family(Keys.VIEWPORT_LAYOUT_PREFIX, family), id) }
    }

    /** Zoom and scroll of one keyboard strip; [prefix] names the strip (e.g. "left"). */
    fun loadCamera(prefix: String, defaultHorizontalFraction: Float) = KeyboardCameraConfig(
        scale = inputPrefs.getFloat(prefix + Keys.CAMERA_SCALE, 1f),
        horizontalFraction = inputPrefs.getFloat(prefix + Keys.CAMERA_HORIZONTAL, defaultHorizontalFraction),
        verticalFraction = inputPrefs.getFloat(prefix + Keys.CAMERA_VERTICAL, 0.5f),
        locked = inputPrefs.getBoolean(prefix + Keys.CAMERA_LOCKED, true)
    )

    fun saveCamera(prefix: String, camera: KeyboardCameraConfig) {
        inputPrefs.save {
            putFloat(prefix + Keys.CAMERA_SCALE, camera.scale)
            putFloat(prefix + Keys.CAMERA_HORIZONTAL, camera.horizontalFraction)
            putFloat(prefix + Keys.CAMERA_VERTICAL, camera.verticalFraction)
            putBoolean(prefix + Keys.CAMERA_LOCKED, camera.locked)
        }
    }

    /** The custom profile in use for [family], or null for none. */
    fun activeCustomProfileId(family: AppleKeyboardFamily): String? =
        inputPrefs.getString(Keys.family(Keys.ACTIVE_PROFILE_PREFIX, family), null)

    fun setActiveCustomProfileId(family: AppleKeyboardFamily, profileId: String?) {
        val key = Keys.family(Keys.ACTIVE_PROFILE_PREFIX, family)
        inputPrefs.save { if (profileId == null) remove(key) else putString(key, profileId) }
    }

    // --- Haptics (touch controls) ---

    /** Off until the user turns it on, so updating doesn't suddenly start buzzing. */
    var hapticsEnabled: Boolean
        get() = inputPrefs.getBoolean(Keys.HAPTICS_ENABLED, false)
        set(value) = inputPrefs.save { putBoolean(Keys.HAPTICS_ENABLED, value) }

    var hapticStrengthPercent: Int
        get() = inputPrefs.getInt(Keys.HAPTIC_STRENGTH, TouchHaptics.DEFAULT_STRENGTH_PERCENT)
            .coerceIn(Pocket6502Constants.PERCENT_RANGE)
        set(value) = inputPrefs.save { putInt(Keys.HAPTIC_STRENGTH, value) }

    var hapticLengthMs: Int
        get() = inputPrefs.getInt(Keys.HAPTIC_LENGTH, TouchHaptics.DEFAULT_LENGTH_MS)
            .coerceIn(TouchHaptics.MIN_LENGTH_MS, TouchHaptics.MAX_LENGTH_MS)
        set(value) = inputPrefs.save { putInt(Keys.HAPTIC_LENGTH, value) }

    // --- Speed and sound ---

    override var speedPercent: Int
        get() = systemPrefs.getInt(Keys.SPEED, Pocket6502Constants.DEFAULT_SPEED_PERCENT).let { stored ->
            if (stored in Pocket6502Constants.SPEED_PRESETS) stored else Pocket6502Constants.DEFAULT_SPEED_PERCENT
        }
        set(value) = systemPrefs.save { putInt(Keys.SPEED, value) }

    override var audioMuted: Boolean
        get() = systemPrefs.getBoolean(Keys.AUDIO_MUTED, false)
        set(value) = systemPrefs.save { putBoolean(Keys.AUDIO_MUTED, value) }

    override var speakerVolumePercent: Int
        get() = systemPrefs.getInt(Keys.SPEAKER_VOLUME, Pocket6502Constants.DEFAULT_VOLUME_PERCENT)
            .coerceIn(Pocket6502Constants.PERCENT_RANGE)
        set(value) = systemPrefs.save { putInt(Keys.SPEAKER_VOLUME, value) }

    override var mockingboardVolumePercent: Int
        get() = systemPrefs.getInt(Keys.MOCKINGBOARD_VOLUME, Pocket6502Constants.DEFAULT_VOLUME_PERCENT)
            .coerceIn(Pocket6502Constants.PERCENT_RANGE)
        set(value) = systemPrefs.save { putInt(Keys.MOCKINGBOARD_VOLUME, value) }

    // --- Last session ---

    /** GAME → AUTOSAVE SESSION. Written at once: it decides whether leaving saves. */
    var sessionOnStart: SessionOnStart
        get() = SessionOnStart.fromId(systemPrefs.getString(Keys.SESSION_ON_START, null))
        set(value) { systemPrefs.edit().putString(Keys.SESSION_ON_START, value.id).commit() }

    // --- Folders ---

    var diskFolderUri: Uri?
        get() = diskPrefs.getString(Keys.DISK_FOLDER, null)?.let { Uri.parse(it) }
        set(value) = diskPrefs.save { putString(Keys.DISK_FOLDER, value?.toString()) }

    /** The folder ROMs were last imported from, or null. */
    var romFolderUri: Uri?
        get() = romPrefs.getString(Keys.ROM_FOLDER, null)?.let { Uri.parse(it) }
        set(value) = romPrefs.save { if (value == null) remove(Keys.ROM_FOLDER) else putString(Keys.ROM_FOLDER, value.toString()) }
}