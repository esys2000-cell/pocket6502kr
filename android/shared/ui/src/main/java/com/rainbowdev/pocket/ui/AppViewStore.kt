package com.rainbowdev.pocket.ui

import android.content.Context
import com.rainbowdev.pocket.core.PocketConstants
import com.rainbowdev.pocket.core.settings.SettingsFiles
import com.rainbowdev.pocket.core.settings.save

/**
 * How the game picture is shown, in the app's settings: VIEW → SHADER
 * ([ShaderStore]), VIEW → MAGNIFIER ([MagnifierStore]) and the picture's size.
 *
 * | Setting | File | Key | Default |
 * |---|---|---|---|
 * | Shader | input_system | video_shader | OFF |
 * | Shader sliders | input_system | shader.<shader>.<setting> | each setting's own |
 * | Viewport size | input_system | game_viewport_scale | 1 (100 %) |
 * | Magnifier on | input_system | magnifier_on | false (OFF) |
 * | Lens zoom | input_system | magnifier_zoom | 2× ([LensZoom.DEFAULT]); a [LensZoom] name |
 * | Lens place | input_system | lens_across, lens_down | 0.5, 0.5 (the middle) |
 * | Lens size | input_system | lens_width, lens_height | 0.6, 0.25 (of the picture) |
 */
class AppViewStore(context: Context) : ShaderStore, ViewportStore, MagnifierStore {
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
                    .coerceIn(PocketConstants.PERCENT_RANGE)
            )
        }
    }

    override fun setShaderSettingPercent(key: String, percent: Int) {
        input.save { putInt(SHADER_SETTING_PREFIX + key, percent.coerceIn(PocketConstants.PERCENT_RANGE)) }
    }

    override var gameViewportScale: Float
        get() = input.getFloat(VIEWPORT_SCALE, 1f).coerceIn(VIEWPORT_SCALE_RANGE)
        set(value) = input.save { putFloat(VIEWPORT_SCALE, value) }

    override var magnifierOn: Boolean
        get() = input.getBoolean(MAGNIFIER_ON, false)
        set(value) = input.save { putBoolean(MAGNIFIER_ON, value) }

    /** An unknown name (from a newer version) reads as [LensZoom.DEFAULT]. */
    override var magnifierZoom: LensZoom
        get() = LensZoom.entries.firstOrNull { it.name == input.getString(MAGNIFIER_ZOOM, null) } ?: LensZoom.DEFAULT
        set(value) = input.save { putString(MAGNIFIER_ZOOM, value.name) }

    override var lensPlace: LensPlace
        get() = LensPlace.within(input.getFloat(LENS_ACROSS, LensPlace.MIDDLE.across), input.getFloat(LENS_DOWN, LensPlace.MIDDLE.down))
        set(value) = input.save { putFloat(LENS_ACROSS, value.across); putFloat(LENS_DOWN, value.down) }

    override var lensSize: LensSize
        get() = LensSize.within(input.getFloat(LENS_WIDTH, LensSize.DEFAULT.width), input.getFloat(LENS_HEIGHT, LensSize.DEFAULT.height))
        set(value) = input.save { putFloat(LENS_WIDTH, value.width); putFloat(LENS_HEIGHT, value.height) }

    private companion object {
        // Changing a key loses that setting unless a migration step moves it.
        const val VIDEO_SHADER = "video_shader"
        const val SHADER_SETTING_PREFIX = "shader."
        const val VIEWPORT_SCALE = "game_viewport_scale"
        const val MAGNIFIER_ON = "magnifier_on"
        const val MAGNIFIER_ZOOM = "magnifier_zoom"
        const val LENS_ACROSS = "lens_across"
        const val LENS_DOWN = "lens_down"
        const val LENS_WIDTH = "lens_width"
        const val LENS_HEIGHT = "lens_height"
    }
}
