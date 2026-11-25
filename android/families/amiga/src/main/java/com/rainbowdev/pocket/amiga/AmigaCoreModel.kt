package com.rainbowdev.pocket.amiga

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
    /** The file PUAE looks for in its system folder as its Kickstart. */
    val kickstart: String
) {
    A500("A500", "Amiga 500", "A500", "kick34005.A500"),
    A1200("A1200", "Amiga 1200", "A1200", "kick40068.A1200")
}
