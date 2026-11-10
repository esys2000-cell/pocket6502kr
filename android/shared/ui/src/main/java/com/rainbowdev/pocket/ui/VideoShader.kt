package com.rainbowdev.pocket.ui

import androidx.annotation.RawRes
import com.rainbowdev.pocket.ui.R

/**
 * One adjustable shader setting, shown as a 0–100% slider. [key] is what
 * settings store, so it must never change once released.
 */
data class ShaderSetting(
    val key: String,
    /** The fragment shader's float uniform this sets. */
    val uniform: String,
    /** The slider's name. */
    val label: String,
    /** Uniform values at 0% and 100%. */
    val min: Float,
    val max: Float,
    val defaultPercent: Int
) {
    fun valueAt(percent: Int): Float = min + (max - min) * percent.coerceIn(0, 100) / 100f
}

/**
 * One entry in the shader catalogue. [id] is what settings and save states
 * store, so it must never change once released.
 */
data class ShaderSpec(
    val id: String,
    /** Row in VIEW › SHADER. */
    val label: String,
    /** Value next to SHADER on the VIEW page, which has little room. */
    val shortLabel: String,
    @RawRes val fragmentShader: Int,
    val settings: List<ShaderSetting> = emptyList()
)

/** Settings used by more than one shader. Each shader stores its own value. */
// 40% = 0.10, the curve tested on the phone. Stops short of a fishbowl look.
private val CURVE = ShaderSetting("curve", "uCurve", "CURVE", min = 0f, max = 0.25f, defaultPercent = 40)
// Darkness of the gaps between lines; stops short of fully black.
private val DARKNESS = ShaderSetting("darkness", "uDarkness", "DARKNESS", min = 0f, max = 0.8f, defaultPercent = 50)

/** Every shader, in menu order. OFF is always first. */
object ShaderCatalog {
    val OFF = ShaderSpec("off", "OFF", "OFF", R.raw.shader_off)
    val SHARP = ShaderSpec("sharp", "SHARP", "SHARP", R.raw.shader_sharp)
    val SCANLINES = ShaderSpec(
        "scanlines", "SCANLINES", "SCAN", R.raw.shader_scanlines,
        settings = listOf(DARKNESS)
    )
    val LCD = ShaderSpec(
        "lcd", "LCD", "LCD", R.raw.shader_lcd,
        settings = listOf(
            ShaderSetting("grid", "uGrid", "GRID", min = 0f, max = 0.6f, defaultPercent = 50)
        )
    )
    val CURVED_CRT = ShaderSpec(
        "curved_crt", "CURVED CRT", "CURVED", R.raw.shader_curved_crt,
        settings = listOf(CURVE)
    )
    val FULL_CRT = ShaderSpec(
        "full_crt", "FULL CRT", "CRT", R.raw.shader_full_crt,
        settings = listOf(CURVE, DARKNESS.copy(label = "SCANLINES"))
    )

    val all: List<ShaderSpec> = listOf(OFF, SHARP, SCANLINES, LCD, CURVED_CRT, FULL_CRT)

    fun byId(id: String?): ShaderSpec? = all.firstOrNull { it.id == id }

    fun byIdOrOff(id: String?): ShaderSpec = byId(id) ?: OFF

    /** Key for one setting's value, unique across all shaders. */
    fun settingKey(spec: ShaderSpec, setting: ShaderSetting): String = "${spec.id}.${setting.key}"

    /** Uniform values for [spec], in [ShaderSpec.settings] order. */
    fun uniformValues(spec: ShaderSpec, percents: Map<String, Int>): FloatArray =
        FloatArray(spec.settings.size) { i ->
            val setting = spec.settings[i]
            setting.valueAt(percents[settingKey(spec, setting)] ?: setting.defaultPercent)
        }
}
