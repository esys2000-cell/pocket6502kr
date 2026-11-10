package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.ScreenPart
import org.junit.Assert.assertEquals
import org.junit.Test

class ShaderSettingsUiTest {
    private val store = object : ShaderStore {
        override var videoShaderId = ShaderCatalog.OFF.id
        val settings = mutableMapOf<String, Int>()
        override fun shaderSettingPercents() = settings.toMap()
        override fun setShaderSettingPercent(key: String, percent: Int) { settings[key] = percent }
    }
    private val shown = ScreenPart.of(ShaderSettingsUi.shown(store))
    private val shader = ShaderSettingsUi(shown, store)
    private val spec = ShaderCatalog.all.first { it.settings.isNotEmpty() }

    @Test
    fun shaderSettingsAreKeptInRangeAndReset() {
        val setting = spec.settings.first()
        val key = ShaderCatalog.settingKey(spec, setting)
        shader.select(spec.id)
        assertEquals(spec, shown.current.spec)
        assertEquals(spec.id, store.videoShaderId)
        shader.setSettingPercent(key, 250)
        assertEquals(100, shown.current.settingPercents[key])
        shader.resetSettings(spec.id)
        assertEquals(setting.defaultPercent, store.settings[key])
    }

    @Test
    fun aSavesShaderIsShownNotKept() {
        shader.restore(spec.id)
        assertEquals(spec.id, shader.id)
        assertEquals(ShaderCatalog.OFF.id, store.videoShaderId)
    }

    @Test
    fun anOlderOrNewerSavesShaderKeepsTheCurrentOne() {
        shader.select(spec.id)
        shader.restore(null)
        shader.restore("from-a-newer-version")
        assertEquals(spec, shown.current.spec)
    }
}
