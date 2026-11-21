package com.pocket6502

import com.pocket6502.asimov.AsimovSource
import com.rainbowdev.pocket.atari.online.AtarimaniaSource
import com.rainbowdev.pocket.design.hints.PlacedHint
import com.rainbowdev.pocket.library.OnlineLibrary
import com.rainbowdev.pocket.online.OnlineBrowser
import com.rainbowdev.pocket.online.OnlineHints

/** What the online flavour adds: its online libraries, a button each on every machine, and their hints. */
object OnlineFeature {
    val hints: List<PlacedHint> = OnlineHints.PLACED

    val libraries: List<OnlineLibrary> = listOf(
        OnlineBrowser(AsimovSource),
        OnlineBrowser(AtarimaniaSource.LIBRARY)
    )
}
