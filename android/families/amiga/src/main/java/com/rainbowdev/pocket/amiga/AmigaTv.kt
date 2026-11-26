package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.FrameSize

/**
 * The TV an Amiga was made for: European (PAL, 50 frames a second) or
 * American (NTSC, 60). Its video chip set the standard, not its Kickstart,
 * so both TVs' A500s start the same ROM. Sizes are in hires with lines
 * doubled, as the family always asks PUAE for ([AmigaMachine.options]).
 */
enum class AmigaTv(
    /** The standard as PUAE's `puae_video_standard` names it. */
    val coreValue: String,
    /** After the machine's name in SYS → MODEL: the PAL machine's is the plain one. */
    val labelSuffix: String,
    /** PUAE's whole frame (`puae_crop` disabled): the overscan a TV could show, 287 lines on PAL and 242 on NTSC (measured, AmigaBorderTest). */
    val frame: FrameSize,
    /** The standard screen, the display window Kickstart opens (320 wide in low resolution), which filled a TV's 4:3. */
    val standardScreen: FrameSize
) {
    /** 256 lines: DIWSTRT $2C81 to DIWSTOP $2CC1. */
    PAL("PAL", "", FrameSize(720, 574), FrameSize(640, 512)),

    /** 200 lines: DIWSTRT $2C81 to DIWSTOP $F4C1. */
    NTSC("NTSC", " NTSC", FrameSize(720, 484), FrameSize(640, 400))
}
