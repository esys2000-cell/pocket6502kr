package com.rainbowdev.pocket.design.hints

import com.rainbowdev.pocket.core.FAKE_TERMS

/** The shared hints in [FAKE_TERMS]' words, with a made-up text for each hint a family writes. */
internal object FakeHintTexts {
    val TEXTS = FamilyHintTexts(FAKE_TERMS, HintCatalog.FAMILY_WRITTEN.associateWith { "The Orb's words for ${it.key}." })
    val SHARED = HintCatalog.shared(TEXTS)
}
