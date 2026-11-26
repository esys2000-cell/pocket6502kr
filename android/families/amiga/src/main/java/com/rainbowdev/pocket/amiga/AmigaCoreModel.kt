package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.ModelGroup

/**
 * The machine PUAE builds, whichever TV it was made for ([AmigaTv]): the
 * A500 and the A1200, each the same chips and Kickstart on either TV but
 * for the video chip's standard.
 */
enum class AmigaCoreModel(
    /** As SYS → MODEL and catalogs name it: "A500". */
    val label: String,
    /** "Amiga 500". */
    val fullName: String,
    /** As the core's `puae_model` names it. */
    val value: String,
    /** The file PUAE looks for in its system folder as its Kickstart, and WHDLoad as its image of it. */
    val kickstart: String,
    /** Its Kickstart chip's own size: an image WHDLoad loads is exactly this. */
    val kickstartBytes: Int,
    /** It runs WHDLoad games: WHDLoad needs Kickstart 2.0 (V37) or later, which the A500's 1.3 isn't. */
    val runsWhdload: Boolean
) {
    A500("A500", "Amiga 500", "A500", "kick34005.A500", kickstartBytes = 256 * 1024, runsWhdload = false),
    A1200("A1200", "Amiga 1200", "A1200", "kick40068.A1200", kickstartBytes = 512 * 1024, runsWhdload = true);

    /** The group its models are in, PAL and NTSC: the games that start on it. */
    val group: ModelGroup get() = if (runsWhdload) AmigaModel.A1200_GROUP else AmigaModel.A500_GROUP
}
