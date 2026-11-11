package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.Engine
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.requireOneBootSlotPerFormat
import com.rainbowdev.pocket.core.settings.FamilySettings
import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.design.hints.FamilyHints
import com.rainbowdev.pocket.library.GameRules
import com.rainbowdev.pocket.library.ProgramReaders
import com.rainbowdev.pocket.roms.RomCatalog
import com.rainbowdev.pocket.words.BuiltInWordList

/**
 * One family of machines an app runs: its parts, built once by the app's
 * Application and combined with the app's other families ([AppMachines]). A
 * plain class holding parts, each small and separately tested, not an
 * interface with logic (SHARED_MODULES_DESIGN.md section 4.1).
 */
class MachineFamily(
    /** "apple": stable, for logs and stored names. */
    val id: String,
    val models: ModelCatalog,
    /** Every media slot any of its models has, as the drives keep them; no two booting ones take the same format. */
    val slots: List<MediaSlot>,
    /** A new engine for a screen: one that runs whichever model is started. */
    val createEngine: () -> Engine,
    /** Where its answers to the settings only some families have are stored; none by default. */
    val settings: FamilySettings = FamilySettings(),
    /** The picture before a machine runs: the splash's size, and the first guess at a frame's. */
    val startFrame: FrameSize,
    val roms: RomCatalog,
    /** Its steps upgrading its own fields in saves ([com.rainbowdev.pocket.saves.BookmarkCodec]). */
    val saveUpgrades: List<FormatUpgrade>,
    /** Which model a game starts on, and what a disk's programs are. */
    val games: GameRules,
    val programs: ProgramReaders,
    /** WORDS's lists of its machines' commands, after English in the book ([com.rainbowdev.pocket.words.WordListCatalog]). */
    val wordLists: List<BuiltInWordList>,
    /** Its texts for the shared hints about its machine alone, and its own hints ([com.rainbowdev.pocket.design.hints.HintCatalogs]). */
    val hints: FamilyHints,
    /** Its steps upgrading its own fields in the library's snapshots ([com.rainbowdev.pocket.library.SnapshotCodec]). */
    val librarySnapshotUpgrades: List<FormatUpgrade>,
    /** Its own owners for a screen, built on the shared ones ([FamilyWiring]). */
    val createOwners: (FamilyWiring) -> FamilyOwners
) {
    init {
        requireOneBootSlotPerFormat(slots)
    }
}
