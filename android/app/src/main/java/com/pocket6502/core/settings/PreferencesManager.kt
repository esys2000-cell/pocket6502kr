package com.pocket6502.core.settings

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.pocket6502.core.AppleModel
import com.pocket6502.core.IigsSystemDisk
import com.pocket6502.core.InputSelection
import com.pocket6502.core.MachineSettingsStore
import com.pocket6502.core.AppleSpeeds
import com.pocket6502.core.MachineSpeeds
import com.pocket6502.core.Pocket6502Constants
import com.pocket6502.core.SessionOnStart
import com.pocket6502.core.ShaderCatalog
import com.pocket6502.core.VideoMode
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.FullKeyboardOpacity
import com.pocket6502.input.TouchHaptics
import com.pocket6502.words.WordListChoice
import com.pocket6502.words.WordListsStore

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
 * | Last II / IIe model (what Apple II games start on, from the IIgs) | input_system | apple_ii_model | the Apple model, if a II / IIe, else [AppleModel.DEFAULT] |
 * | Video mode | input_system | video_mode | [VideoMode.DEFAULT] |
 * | Shader | input_system | video_shader | OFF |
 * | Shader sliders | input_system | shader.<shader>.<setting> | each setting's own |
 * | Full keyboard opacity | input_system | full_keyboard_opacity_percent | [FullKeyboardOpacity.DEFAULT] |
 * | Input mode (INPUT: SPLIT / FULL / CONTROLLER / TOUCHSCREEN / WORDS) | input_system | input_mode | FULL |
 * | Full keyboard's keys hidden (keyboard button) | input_system | full_keyboard_hidden | on (hidden) |
 * | Keyboard pulled down: the input the button goes back to | input_system | full_return_mode | none |
 * | Viewport size | input_system | game_viewport_scale | 1 (100 %) |
 * | Active custom profile | input_system | custom_active_profile_<family> | none |
 * | WORDS's word lists on ([com.pocket6502.words.WordListChoice]) | input_system | words_lists_<family> | English only |
 * | Haptics on | input_system | haptics_enabled | off |
 * | Haptic strength | input_system | haptic_strength_percent | [TouchHaptics.DEFAULT_STRENGTH_PERCENT] |
 * | Haptic length | input_system | haptic_length_ms | [TouchHaptics.DEFAULT_LENGTH_MS] |
 * | Controllers already asked about (each is asked about once) | input_system | controllers_asked | none |
 * | HELP → HINTS on | input_system | hints_enabled | on |
 * | Hints already shown ([com.pocket6502.hints.HintId.key]) | input_system | hints_seen | none |
 * | Speed, II / IIe | emulator_settings | speed_percent ([AppleSpeeds.II]) | [MachineSpeeds.STOCK_PERCENT] |
 * | Speed, IIgs | emulator_settings | speed_percent_iigs ([AppleSpeeds.IIGS]) | [MachineSpeeds.STOCK_PERCENT] |
 * | Mute | emulator_settings | audio_muted | off |
 * | Speaker volume | emulator_settings | speaker_volume_percent | [Pocket6502Constants.DEFAULT_VOLUME_PERCENT] |
 * | Mockingboard volume | emulator_settings | mockingboard_volume_percent | [Pocket6502Constants.DEFAULT_VOLUME_PERCENT] |
 * | Last session on start (GAME → AUTOSAVE SESSION) | emulator_settings | session_on_start | [SessionOnStart.DEFAULT] |
 * | Disk folder | disk_library | disk_folder_uri | none |
 * | IIgs System disk (disk browser, GS/OS row) | disk_library | iigs_system_disk_uri / _name / _path | none |
 * | ROM folder | rom_library | rom_folder_uri | none |
 *
 * Getters also tidy what they read (clamp to range, unknown → default), so a
 * bad saved value never breaks the app.
 */
class PreferencesManager(context: Context) : MachineSettingsStore, WordListsStore {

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
        const val APPLE_II_MODEL = "apple_ii_model"
        const val VIDEO_MODE = "video_mode"
        const val SHOW_BORDER = "show_border"
        const val VIDEO_SHADER = "video_shader"
        const val SHADER_SETTING_PREFIX = "shader."
        const val FULL_KEYBOARD_OPACITY = "full_keyboard_opacity_percent"
        const val INPUT_MODE = "input_mode"
        const val FULL_KEYBOARD_HIDDEN = "full_keyboard_hidden"
        const val FULL_RETURN_MODE = "full_return_mode"
        const val VIEWPORT_SCALE = "game_viewport_scale"
        const val ACTIVE_PROFILE_PREFIX = "custom_active_profile_"
        const val WORD_LISTS_PREFIX = "words_lists_"
        const val HAPTICS_ENABLED = "haptics_enabled"
        const val HAPTIC_STRENGTH = "haptic_strength_percent"
        const val HAPTIC_LENGTH = "haptic_length_ms"
        const val CONTROLLERS_ASKED = "controllers_asked"
        const val HINTS_ENABLED = "hints_enabled"
        const val HINTS_SEEN = "hints_seen"

        // emulator_settings (the speeds' keys are MachineSpeeds.settingKey)
        const val AUDIO_MUTED = "audio_muted"
        const val SPEAKER_VOLUME = "speaker_volume_percent"
        const val MOCKINGBOARD_VOLUME = "mockingboard_volume_percent"
        const val SESSION_ON_START = "session_on_start"

        // disk_library
        const val DISK_FOLDER = "disk_folder_uri"
        const val IIGS_SYSTEM_DISK_URI = "iigs_system_disk_uri"
        const val IIGS_SYSTEM_DISK_NAME = "iigs_system_disk_name"
        const val IIGS_SYSTEM_DISK_PATH = "iigs_system_disk_path"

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

    override var appleModelId: Int
        get() = inputPrefs.getInt(Keys.APPLE_MODEL, AppleModel.DEFAULT.nativeId)
        set(value) = inputPrefs.save { putInt(Keys.APPLE_MODEL, value) }

    /**
     * The II / IIe last used ([AppleModel.isAppleII]): Apple II games start on
     * it while the IIgs is the current machine ([AppleModel.forGame]). Before
     * it was first saved, the Apple model, if that's a II / IIe.
     */
    override var appleIIModel: AppleModel
        get() = AppleModel.fromNativeId(inputPrefs.getInt(Keys.APPLE_II_MODEL, -1))?.takeIf { it.isAppleII }
            ?: AppleModel.fromNativeId(appleModelId)?.takeIf { it.isAppleII }
            ?: AppleModel.DEFAULT
        set(value) {
            require(value.isAppleII) { "$value isn't an Apple II model" }
            inputPrefs.save { putInt(Keys.APPLE_II_MODEL, value.nativeId) }
        }

    override var videoModeIndex: Int
        get() = inputPrefs.getInt(Keys.VIDEO_MODE, VideoMode.DEFAULT.nativeIndex)
        set(value) = inputPrefs.save { putInt(Keys.VIDEO_MODE, value) }

    override var showBorder: Boolean
        get() = inputPrefs.getBoolean(Keys.SHOW_BORDER, true)
        set(value) = inputPrefs.save { putBoolean(Keys.SHOW_BORDER, value) }

    /** Shader catalogue id; unknown ids (e.g. from a newer version) read as OFF. */
    override var videoShaderId: String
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

    override fun setShaderSettingPercent(key: String, percent: Int) {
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

    /** On for everyone, new installs and updates alike, until switched off in HELP → HINTS. */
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

    /** The custom profile in use for [family], or null for none. */
    fun activeCustomProfileId(family: AppleKeyboardFamily): String? =
        inputPrefs.getString(Keys.family(Keys.ACTIVE_PROFILE_PREFIX, family), null)

    fun setActiveCustomProfileId(family: AppleKeyboardFamily, profileId: String?) {
        val key = Keys.family(Keys.ACTIVE_PROFILE_PREFIX, family)
        inputPrefs.save { if (profileId == null) remove(key) else putString(key, profileId) }
    }

    override fun wordLists(family: AppleKeyboardFamily): WordListChoice? =
        inputPrefs.getString(Keys.family(Keys.WORD_LISTS_PREFIX, family), null)?.let(WordListChoice::parse)

    override fun setWordLists(family: AppleKeyboardFamily, choice: WordListChoice) =
        inputPrefs.save { putString(Keys.family(Keys.WORD_LISTS_PREFIX, family), choice.serialize()) }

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

    /** Each machine's pick under its own key ([MachineSpeeds.settingKey]); the II/IIe's is the old `speed_percent`. */
    override fun speedPercent(speeds: MachineSpeeds): Int =
        speeds.validOrStock(systemPrefs.getInt(speeds.settingKey, MachineSpeeds.STOCK_PERCENT))

    override fun setSpeedPercent(speeds: MachineSpeeds, percent: Int) =
        systemPrefs.save { putInt(speeds.settingKey, percent) }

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

    /**
     * The IIgs System disk (the disk browser's GS/OS row): the GS/OS disk
     * the IIgs starts a game that can't start itself with (IIGS_DESIGN.md
     * section 7). Null: none chosen. The file may since have gone; the start
     * checks.
     */
    var iigsSystemDisk: IigsSystemDisk.Ref?
        get() {
            val uri = diskPrefs.getString(Keys.IIGS_SYSTEM_DISK_URI, null) ?: return null
            val name = diskPrefs.getString(Keys.IIGS_SYSTEM_DISK_NAME, null) ?: return null
            return IigsSystemDisk.Ref(uri, name, diskPrefs.getString(Keys.IIGS_SYSTEM_DISK_PATH, null))
        }
        set(value) = diskPrefs.save {
            if (value == null) {
                remove(Keys.IIGS_SYSTEM_DISK_URI); remove(Keys.IIGS_SYSTEM_DISK_NAME); remove(Keys.IIGS_SYSTEM_DISK_PATH)
            } else {
                putString(Keys.IIGS_SYSTEM_DISK_URI, value.uri)
                putString(Keys.IIGS_SYSTEM_DISK_NAME, value.name)
                if (value.folderPath == null) remove(Keys.IIGS_SYSTEM_DISK_PATH)
                else putString(Keys.IIGS_SYSTEM_DISK_PATH, value.folderPath)
            }
        }

    /** The folder ROMs were last imported from, or null. */
    var romFolderUri: Uri?
        get() = romPrefs.getString(Keys.ROM_FOLDER, null)?.let { Uri.parse(it) }
        set(value) = romPrefs.save { if (value == null) remove(Keys.ROM_FOLDER) else putString(Keys.ROM_FOLDER, value.toString()) }
}