package com.rainbowdev.pocket.family

import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.library.GameRules
import com.rainbowdev.pocket.library.ProgramReader

/** How the game library reads a family's games, and keeps what it found. */
class FamilyLibrary(
    /** Which model a game starts on, and how a set of disks makes one game. */
    val games: GameRules,
    /**
     * What a disk's programs are: a reader for each of its disk systems;
     * empty when it reads none (its models don't start programs). The app
     * reads at least one, across its families ([com.rainbowdev.pocket.library.ProgramReaders]).
     */
    val programs: List<ProgramReader>,
    /** Its steps upgrading its own fields in the library's snapshots ([com.rainbowdev.pocket.library.SnapshotCodec]). */
    val snapshotUpgrades: List<FormatUpgrade>
)
