package com.rainbowdev.pocket.design.hints

/**
 * A family's part of the hints: [written], its text for each hint in
 * [HintCatalog.FAMILY_WRITTEN], whose words are about its machine alone;
 * and [placed], its own hints among the shared ones ([HintCatalog.with]).
 * The rest of the shared hints name the machine in the chosen model's
 * terms, not the family's ([HintCatalogs]).
 */
class FamilyHints(val written: Map<HintId, String>, val placed: List<PlacedHint>)
