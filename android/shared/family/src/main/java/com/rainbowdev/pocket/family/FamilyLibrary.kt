package com.rainbowdev.pocket.family

import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.library.GameRules
import com.rainbowdev.pocket.library.ProgramReaders

/** How the game library reads a family's games, and keeps what it found. */
class FamilyLibrary(
    /** Which model a game starts on, and how a set of disks makes one game. */
    val games: GameRules,
    /** What a disk's programs are. */
    val programs: ProgramReaders,
    /** Its steps upgrading its own fields in the library's snapshots ([com.rainbowdev.pocket.library.SnapshotCodec]). */
    val snapshotUpgrades: List<FormatUpgrade>
)
