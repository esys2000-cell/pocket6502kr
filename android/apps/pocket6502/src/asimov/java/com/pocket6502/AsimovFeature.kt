package com.pocket6502

import com.pocket6502.asimov.AsimovSource
import com.rainbowdev.pocket.design.hints.PlacedHint
import com.rainbowdev.pocket.library.OnlineLibrary
import com.rainbowdev.pocket.online.OnlineBrowser
import com.rainbowdev.pocket.online.OnlineHints

/** What the asimov flavour adds: the Asimov library and its hints. */
object AsimovFeature {
    val hints: List<PlacedHint> = OnlineHints.PLACED

    val library: OnlineLibrary? = OnlineBrowser(AsimovSource)
}
