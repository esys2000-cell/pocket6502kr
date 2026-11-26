package com.pocket6502

import com.rainbowdev.pocket.design.hints.PlacedHint
import com.rainbowdev.pocket.library.OnlineLibrary
import com.rainbowdev.pocket.roms.RomDownloads

/** The offline flavour adds nothing: no online libraries and no GET, so no network code. */
object OnlineFeature {
    val hints: List<PlacedHint> = emptyList()

    val libraries: List<OnlineLibrary> = emptyList()

    val romDownloads: RomDownloads? = null
}
