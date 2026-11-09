package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.Pocket6502Constants
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.saves.SavedShader

/** VIEW → SHADER as the screen shows it: the shader, and each of its sliders. */
data class ShaderUi(
    val spec: ShaderSpec = ShaderCatalog.OFF,
    /** Slider percent per shader setting, keyed by [ShaderCatalog.settingKey]. */
    val settingPercents: Map<String, Int> = emptyMap()
)

/** Where VIEW → SHADER is kept between runs (the app's settings; a map in tests). */
interface ShaderStore {
    /** Shader catalogue id; unknown ids (e.g. from a newer version) read as OFF. */
    var videoShaderId: String
    /** Every shader setting's slider value in percent, keyed by [ShaderCatalog.settingKey]. */
    fun shaderSettingPercents(): Map<String, Int>
    fun setShaderSettingPercent(key: String, percent: Int)
}

/**
 * VIEW → SHADER: the picture's shader and its sliders, shown ([shown]) and
 * kept ([store]). A save state records the shader and puts it back
 * ([SavedShader]).
 */
class ShaderSettingsUi(
    private val shown: ScreenPart<ShaderUi>,
    private val store: ShaderStore
) : SavedShader {

    override val id: String get() = shown.current.spec.id

    /** Shown, not kept: the shader picked in VIEW stays the one the next run starts with. */
    override fun restore(id: String?) {
        val spec = ShaderCatalog.byId(id) ?: return
        shown.update { it.copy(spec = spec) }
    }

    fun select(id: String) {
        val spec = ShaderCatalog.byIdOrOff(id)
        if (spec == shown.current.spec) return
        shown.update { it.copy(spec = spec) }
        store.videoShaderId = spec.id
    }

    /** Saved while dragging, so it survives the app closing mid-adjustment. */
    fun setSettingPercent(key: String, percent: Int) {
        val value = percent.coerceIn(Pocket6502Constants.PERCENT_RANGE)
        if (shown.current.settingPercents[key] == value) return
        shown.update { it.copy(settingPercents = it.settingPercents + (key to value)) }
        store.setShaderSettingPercent(key, value)
    }

    /** Puts every setting of [shaderId] back to its default. */
    fun resetSettings(shaderId: String) {
        val spec = ShaderCatalog.byId(shaderId) ?: return
        for (setting in spec.settings) {
            setSettingPercent(ShaderCatalog.settingKey(spec, setting), setting.defaultPercent)
        }
    }

    companion object {
        /** What VIEW → SHADER shows at start: the kept shader and sliders. */
        fun shown(store: ShaderStore) = ShaderUi(
            spec = ShaderCatalog.byIdOrOff(store.videoShaderId),
            settingPercents = store.shaderSettingPercents()
        )
    }
}
