package com.rainbowdev.pocket.amiga

/**
 * The machine PUAE builds, whichever TV it was made for ([AmigaTv]): the
 * A500 and the A1200, each the same chips and Kickstart on either TV but
 * for the video chip's standard.
 */
enum class AmigaCoreModel(
    /** As the core's `puae_model` names it, and catalogs do. */
    val value: String,
    /** The file PUAE looks for in its system folder as its Kickstart. */
    val kickstart: String
) {
    A500("A500", "kick34005.A500"),
    A1200("A1200", "kick40068.A1200")
}
