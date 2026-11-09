package com.rainbowdev.pocket.design.hints

import com.rainbowdev.pocket.core.FamilyTerms

/**
 * What the shared hints take from a family ([HintCatalog.shared]): its
 * [terms], and [written], its text for each hint in
 * [HintCatalog.FAMILY_WRITTEN], whose words are about its machine alone.
 */
class FamilyHintTexts(val terms: FamilyTerms, val written: Map<HintId, String>)
