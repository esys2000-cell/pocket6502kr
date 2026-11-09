package com.pocket6502

import com.rainbowdev.pocket.design.hints.HintCatalog
import com.rainbowdev.pocket.design.hints.HintSpec

/** Pocket6502's hints: the shared ones, the Apple family's and the online library's (none offline). */
object Pocket6502Hints {
    val CATALOG: List<HintSpec> = HintCatalog.with(AppleHints.TEXTS, AppleHints.PLACED + AsimovFeature.hints)
}
