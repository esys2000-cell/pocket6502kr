package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.VideoModeChoice
import com.rainbowdev.pocket.core.VideoModes

/**
 * VIEW → VIDEO on the C64: the VIC-II's 16 colours as one of the palettes
 * built into VICE (`vice_external_palette`, its `viciipalette.h`), shown
 * during play without a restart ([C64Machine.videoModes]).
 *
 * Their indexes start at 64, clear of the Apple's modes: a C64 save from
 * before each machine kept its own pick recorded the Apple's number, which
 * then names none of these.
 */
enum class C64Palette(override val index: Int, override val label: String, private val pal: String, private val ntsc: String = pal) :
    VideoModeChoice {
    /** Measured from real VIC-II chips; VICE's own pick for accurate colours. */
    COLODORE(64, "COLODORE", "colodore"),
    /** The community's standard before Colodore, with its NTSC variant on the NTSC C64. */
    PEPTO(65, "PEPTO", "pepto-pal", ntsc = "pepto-ntsc"),
    /** VICE's own: what the app showed before there was a choice. */
    VICE(66, "VICE", "default"),
    AMBER(67, "AMBER", "palette_C64_amber"),
    GREEN(68, "GREEN", "palette_C64_green");

    /** `vice_external_palette`'s value for this palette on [model]. */
    fun coreValue(model: C64Model): String = if (model.ntsc) ntsc else pal

    companion object {
        val MODES = VideoModes(entries, COLODORE, settingKey = "video_mode_c64")
    }
}
