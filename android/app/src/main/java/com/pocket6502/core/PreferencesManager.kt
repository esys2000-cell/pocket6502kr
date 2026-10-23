package com.pocket6502.core

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.pocket6502.input.KeyboardCameraConfig
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.FullKeyboardOpacity
import com.pocket6502.input.TouchHaptics

class PreferencesManager(context: Context) : MachineSettingsStore {

    private val inputPrefs: SharedPreferences =
        context.getSharedPreferences(Pocket6502Constants.PREFS_INPUT_SYSTEM, Context.MODE_PRIVATE)

    private val systemPrefs: SharedPreferences =
        context.getSharedPreferences(Pocket6502Constants.PREFS_EMULATOR_SETTINGS, Context.MODE_PRIVATE)

    private val diskPrefs: SharedPreferences =
        context.getSharedPreferences(Pocket6502Constants.PREFS_DISK_LIBRARY, Context.MODE_PRIVATE)

    // --- Input preferences ---

    var appleModelId: Int
        get() = inputPrefs.getInt("apple_model", AppleModel.DEFAULT.nativeId)
        set(value) = inputPrefs.edit().putInt("apple_model", value).apply()

    override var videoModeIndex: Int
        get() = inputPrefs.getInt("video_mode", VideoMode.DEFAULT.nativeIndex)
        set(value) = inputPrefs.edit().putInt("video_mode", value).apply()

    /** Shader catalogue id; unknown ids (e.g. from a newer version) read as OFF. */
    var videoShaderId: String
        get() = ShaderCatalog.byIdOrOff(inputPrefs.getString("video_shader", null)).id
        set(value) = inputPrefs.edit().putString("video_shader", value).apply()

    /** Every shader setting's slider value in percent, keyed by [ShaderCatalog.settingKey]. */
    fun shaderSettingPercents(): Map<String, Int> = buildMap {
        for (spec in ShaderCatalog.all) for (setting in spec.settings) {
            val key = ShaderCatalog.settingKey(spec, setting)
            put(key, inputPrefs.getInt("shader.$key", setting.defaultPercent).coerceIn(Pocket6502Constants.PERCENT_RANGE))
        }
    }

    fun setShaderSettingPercent(key: String, percent: Int) {
        inputPrefs.edit().putInt("shader.$key", percent.coerceIn(Pocket6502Constants.PERCENT_RANGE)).apply()
    }

    /**
     * Full keyboard opacity, 30–100 % ([FullKeyboardOpacity]). The old
     * 50 / 70 / 90 % index is converted by settings migration step 1.
     */
    var fullKeyboardOpacityPercent: Int
        get() = FullKeyboardOpacity.coerce(
            inputPrefs.getInt("full_keyboard_opacity_percent", FullKeyboardOpacity.DEFAULT)
        )
        set(value) = inputPrefs.edit().putInt("full_keyboard_opacity_percent", FullKeyboardOpacity.coerce(value)).apply()

    var gameViewportScale: Float
        get() = inputPrefs.getFloat("game_viewport_scale", 1f).coerceIn(Pocket6502Constants.VIEWPORT_SCALE_RANGE)
        set(value) = inputPrefs.edit().putFloat("game_viewport_scale", value).apply()

    fun viewportKeyboardLayoutId(family: AppleKeyboardFamily): String? {
        val key = "viewport_keyboard_layout_id_${family.name.lowercase()}"
        return inputPrefs.getString(key, null)
    }

    fun setViewportKeyboardLayoutId(family: AppleKeyboardFamily, id: String) {
        val key = "viewport_keyboard_layout_id_${family.name.lowercase()}"
        inputPrefs.edit().putString(key, id).apply()
    }

    fun loadCamera(prefix: String, defaultHorizontalFraction: Float) = KeyboardCameraConfig(
        scale = inputPrefs.getFloat("${prefix}_scale", 1f),
        horizontalFraction = inputPrefs.getFloat(
            "${prefix}_horizontal_fraction",
            defaultHorizontalFraction
        ),
        verticalFraction = inputPrefs.getFloat("${prefix}_vertical_position", 0.5f),
        locked = inputPrefs.getBoolean("${prefix}_locked", true)
    )

    fun saveCamera(prefix: String, camera: KeyboardCameraConfig) {
        inputPrefs.edit()
            .putFloat("${prefix}_scale", camera.scale)
            .putFloat("${prefix}_horizontal_fraction", camera.horizontalFraction)
            .putFloat("${prefix}_vertical_position", camera.verticalFraction)
            .putBoolean("${prefix}_locked", camera.locked)
            .apply()
    }

    // --- System/emulator preferences ---

    override var speedPercent: Int
        get() = systemPrefs.getInt("speed_percent", Pocket6502Constants.DEFAULT_SPEED_PERCENT).let { stored ->
            if (stored in Pocket6502Constants.SPEED_PRESETS) stored else Pocket6502Constants.DEFAULT_SPEED_PERCENT
        }
        set(value) = systemPrefs.edit().putInt("speed_percent", value).apply()

    override var audioMuted: Boolean
        get() = systemPrefs.getBoolean("audio_muted", false)
        set(value) = systemPrefs.edit().putBoolean("audio_muted", value).apply()

    override var speakerVolumePercent: Int
        get() = systemPrefs.getInt("speaker_volume_percent", Pocket6502Constants.DEFAULT_VOLUME_PERCENT)
            .coerceIn(Pocket6502Constants.PERCENT_RANGE)
        set(value) = systemPrefs.edit().putInt("speaker_volume_percent", value).apply()

    override var mockingboardVolumePercent: Int
        get() = systemPrefs.getInt("mockingboard_volume_percent", Pocket6502Constants.DEFAULT_VOLUME_PERCENT)
            .coerceIn(Pocket6502Constants.PERCENT_RANGE)
        set(value) = systemPrefs.edit().putInt("mockingboard_volume_percent", value).apply()

    // --- Haptics (touch controls) ---

    /** Off until the user turns it on, so updating doesn't suddenly start buzzing. */
    var hapticsEnabled: Boolean
        get() = inputPrefs.getBoolean("haptics_enabled", false)
        set(value) = inputPrefs.edit().putBoolean("haptics_enabled", value).apply()

    var hapticStrengthPercent: Int
        get() = inputPrefs.getInt("haptic_strength_percent", TouchHaptics.DEFAULT_STRENGTH_PERCENT)
            .coerceIn(Pocket6502Constants.PERCENT_RANGE)
        set(value) = inputPrefs.edit().putInt("haptic_strength_percent", value).apply()

    var hapticLengthMs: Int
        get() = inputPrefs.getInt("haptic_length_ms", TouchHaptics.DEFAULT_LENGTH_MS)
            .coerceIn(TouchHaptics.MIN_LENGTH_MS, TouchHaptics.MAX_LENGTH_MS)
        set(value) = inputPrefs.edit().putInt("haptic_length_ms", value).apply()

    // --- Disk library preferences ---

    var diskFolderUri: Uri?
        get() = diskPrefs.getString("disk_folder_uri", null)?.let { Uri.parse(it) }
        set(value) = diskPrefs.edit()
            .putString("disk_folder_uri", value?.toString())
            .apply()
}
