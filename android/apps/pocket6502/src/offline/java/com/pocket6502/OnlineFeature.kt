package com.pocket6502

import com.rainbowdev.pocket.design.hints.PlacedHint
import com.rainbowdev.pocket.library.OnlineLibrary

/** The offline flavour adds nothing: no online libraries, so no network code. */
object OnlineFeature {
    val hints: List<PlacedHint> = emptyList()

    val libraries: List<OnlineLibrary> = emptyList()
}
