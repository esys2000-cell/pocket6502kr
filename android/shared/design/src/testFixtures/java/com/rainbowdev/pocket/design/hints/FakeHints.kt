package com.rainbowdev.pocket.design.hints

import com.rainbowdev.pocket.core.FAKE_TERMS
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.deviceInputs

/**
 * The fake families' parts of the hints, a made-up text for each hint a
 * family writes: the Orb's with the bare keys, the Kit's seen apart; and
 * the shared hints in [FAKE_TERMS]' words.
 */
internal object FakeHints {
    val FAMILY = FamilyHints(written("Orb"), placed = emptyList(), seenTag = null)
    val KIT = FamilyHints(written("Kit"), placed = emptyList(), seenTag = "kit")
    /** What the Orb's machines' devices take: a mouse among them. */
    val ORB_INPUTS = OrbModel.CATALOG.all.flatMapTo(HashSet()) { it.deviceInputs }
    val SHARED = HintCatalog.shared(FAKE_TERMS, FAMILY, ORB_INPUTS)

    /** An app with both families, the Orb first. */
    val BOTH = listOf(HintCatalogs.Family(OrbModel.CATALOG, FAMILY), HintCatalogs.Family(KitModel.CATALOG, KIT))

    private fun written(machine: String) = HintCatalog.FAMILY_WRITTEN.associateWith { "The $machine's words for ${it.key}." }
}
