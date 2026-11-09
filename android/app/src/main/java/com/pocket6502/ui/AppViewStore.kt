package com.pocket6502.ui

import android.content.Context
import com.pocket6502.core.Pocket6502Constants
import com.pocket6502.core.ShaderCatalog
import com.pocket6502.core.ShaderStore
import com.pocket6502.core.settings.SettingsFiles
import com.pocket6502.core.settings.save

/**
 * How the game picture is shown, in the app's settings: VIEW → SHADER
 * ([ShaderStore]) and the picture's size.
 *
 * | Setting | File | Key | Default |
 * |---|---|---|---|
 * | Shader | input_system | video_shader | OFF |
 * | Shader sliders | input_system | shader.<shader>.<setting> | each setting's own |
 * | Viewport size | input_system | game_viewport_scale | 1 (100 %) |
 */
class AppViewStore(context: Context) : ShaderStore {
    private val input = SettingsFiles.open(context, SettingsFiles.INPUT)

    override var videoShaderId: String
        get() = ShaderCatalog.byIdOrOff(input.getString(VIDEO_SHADER, null)).id
        set(value) = input.save { putString(VIDEO_SHADER, value) }

    override fun shaderSettingPercents(): Map<String, Int> = buildMap {
        for (spec in ShaderCatalog.all) for (setting in spec.settings) {
            val key = ShaderCatalog.settingKey(spec, setting)
            put(
                key,
                input.getInt(SHADER_SETTING_PREFIX + key, setting.defaultPercent)
                    .coerceIn(Pocket6502Constants.PERCENT_RANGE)
            )
        }
    }

    override fun setShaderSettingPercent(key: String, percent: Int) {
        input.save { putInt(SHADER_SETTING_PREFIX + key, percent.coerceIn(Pocket6502Constants.PERCENT_RANGE)) }
    }

    var gameViewportScale: Float
        get() = input.getFloat(VIEWPORT_SCALE, 1f).coerceIn(Pocket6502Constants.VIEWPORT_SCALE_RANGE)
        set(value) = input.save { putFloat(VIEWPORT_SCALE, value) }

    private companion object {
        // Changing a key loses that setting unless a migration step moves it.
        const val VIDEO_SHADER = "video_shader"
        const val SHADER_SETTING_PREFIX = "shader."
        const val VIEWPORT_SCALE = "game_viewport_scale"
    }
}
