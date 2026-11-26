package com.rainbowdev.pocket.atari

/** The TV an Atari was made for: European (PAL, 50 fields a second) or American (NTSC, 60). */
enum class AtariTv(
    /** As the core's `atari800_ntscpal` names it. */
    val coreValue: String,
    /** After the machine's name in SYS → MODEL: the PAL machine's is the plain one. */
    val labelSuffix: String
) {
    PAL("PAL", ""),
    NTSC("NTSC", " NTSC")
}
