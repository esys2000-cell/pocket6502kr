package com.rainbowdev.pocket.family

import com.rainbowdev.pocket.core.settings.FamilySettings
import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.design.hints.FamilyHints
import com.rainbowdev.pocket.words.BuiltInWordList

/**
 * One family of machines an app runs: its parts, built once by the app's
 * Application and combined with the app's other families. A
 * plain class holding parts, each small and separately tested, not an
 * interface with logic (SHARED_MODULES_DESIGN.md section 4.1).
 */
class MachineFamily(
    /** "apple": stable, for logs and stored names. */
    val id: String,
    /** Who made its machines, as SYS → MODEL heads their models: "APPLE". */
    val maker: String,
    val machines: FamilyMachines,
    val library: FamilyLibrary,
    /** Its texts for the shared hints about its machine alone, and its own hints ([com.rainbowdev.pocket.design.hints.HintCatalogs]). */
    val hints: FamilyHints,
    /** WORDS's lists of its machines' commands, after English in the book ([com.rainbowdev.pocket.words.WordListCatalog]). */
    val wordLists: List<BuiltInWordList>,
    /** Its steps upgrading its own fields in saves ([com.rainbowdev.pocket.saves.BookmarkCodec]). */
    val saveUpgrades: List<FormatUpgrade>,
    /** Where its answers to the settings only some families have are stored; none by default. */
    val settings: FamilySettings = FamilySettings(),
    /** Its own owners for a screen, built on the shared ones ([FamilyWiring]). */
    val createOwners: (FamilyWiring) -> FamilyOwners
)
