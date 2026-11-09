package com.pocket6502

import com.rainbowdev.pocket.design.hints.PlacedHint
import com.rainbowdev.pocket.library.OnlineLibrary

/** What the asimov flavour adds: the Asimov library and its hints. */
object AsimovFeature {
    val hints: List<PlacedHint> = AsimovHints.PLACED

    val library: OnlineLibrary? = AsimovLibrary
}
