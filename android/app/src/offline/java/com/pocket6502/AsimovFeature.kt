package com.pocket6502

import com.rainbowdev.pocket.design.hints.PlacedHint
import com.rainbowdev.pocket.library.OnlineLibrary

/** The offline flavour adds nothing: no online library, so no network code. */
object AsimovFeature {
    val hints: List<PlacedHint> = emptyList()

    val library: OnlineLibrary? = null
}
