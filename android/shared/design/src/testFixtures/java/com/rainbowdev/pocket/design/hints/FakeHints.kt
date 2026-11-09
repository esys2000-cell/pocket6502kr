package com.rainbowdev.pocket.design.hints

import com.rainbowdev.pocket.core.FAKE_TERMS

/** The Orb family's part of the hints, a made-up text for each hint a family writes, and the shared hints in [FAKE_TERMS]' words. */
internal object FakeHints {
    val FAMILY = FamilyHints(HintCatalog.FAMILY_WRITTEN.associateWith { "The Orb's words for ${it.key}." }, placed = emptyList())
    val SHARED = HintCatalog.shared(FAKE_TERMS, FAMILY)
}
