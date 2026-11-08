package com.pocket6502.core

import com.pocket6502.core.settings.FamilySettings
import com.pocket6502.disk.BookmarkCodec
import com.pocket6502.disk.library.GameRules
import com.pocket6502.disk.library.ProgramReader
import com.pocket6502.disk.library.SnapshotCodec
import com.pocket6502.roms.RomCatalog
import com.pocket6502.words.BuiltInWordList

/**
 * One family of machines an app runs: its parts, built once by the app's
 * Application ([com.pocket6502.PocketApplication]) and passed down. A
 * plain class holding parts, each small and separately tested, not an
 * interface with logic (SHARED_MODULES_DESIGN.md section 4.1).
 */
class MachineFamily(
    /** "apple": stable, for logs and stored names. */
    val id: String,
    val models: ModelCatalog,
    /** Every media slot any of its models has, as the drives keep them. */
    val slots: List<MediaSlot>,
    /** A new engine for a screen: one that runs whichever model is started. */
    val createEngine: () -> Engine,
    /** How the shared texts name its machine. */
    val terms: FamilyTerms,
    /** Where its answers to the settings every family has are stored. */
    val settings: FamilySettings,
    /** The picture before a machine runs: the splash's size, and the first guess at a frame's. */
    val startFrame: FrameSize,
    val roms: RomCatalog,
    /** Its save states, with the family's own fields and upgrades. */
    val saves: BookmarkCodec,
    /** Which model a game starts on, and what a disk's programs are. */
    val games: GameRules,
    val programs: ProgramReader,
    /** WORDS's lists of its machines' commands, after English in the book ([com.pocket6502.words.WordListCatalog]). */
    val wordLists: List<BuiltInWordList>,
    /** The library's stored snapshots, with the family's own upgrades. */
    val librarySnapshots: SnapshotCodec,
    /** Its own owners for a screen, built on the shared ones ([FamilyWiring]). */
    val createOwners: (FamilyWiring) -> FamilyOwners
)
