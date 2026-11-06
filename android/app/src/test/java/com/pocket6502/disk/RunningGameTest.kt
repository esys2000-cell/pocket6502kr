package com.pocket6502.disk

import com.pocket6502.roms.IigsRom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Saves are named after the game that was running, not the disk in D1. */
class RunningGameTest {
    private val witchKing = "Fortress of the Witch King.dsk"
    private val rockyDsk = "Rocky's Boots 4.0 (4am crack).dsk"
    private val rockyZip = "Rocky's Boots 4.0 (4am crack).zip"

    private fun save(
        d1: String = "",
        d2: String? = null,
        hd: String? = null,
        title: String? = null,
        boot: String? = null,
        disks: List<String>? = null,
        rom: String? = null
    ) = GameBookmark(
        id = "s", diskUri = "", diskName = d1, disk2Name = d2, hdName = hd,
        gameTitle = title, bootDisk = boot, gameDisks = disks, iigsRom = rom
    )

    /** A IIgs save loads on the ROM it was made on; an older one (no ROM) on AUTO. */
    @Test
    fun aSaveComesBackOnItsIigsRom() {
        val game = { s: GameBookmark -> RunningGame.fromBookmark(s) { null } }
        assertEquals(IigsRom.ROM_01, game(save(boot = "Alien Mind.2mg", rom = "01"))?.iigsRom)
        assertNull(game(save(boot = "Gate.2mg"))?.iigsRom)
    }

    /** RESET with another game's disk in D1: the machine stays on the ROM it's on. */
    @Test
    fun resetKeepsTheRunningIigsRom() {
        val running = RunningGame("Alien Mind", "Alien Mind.2mg", null, iigsRom = IigsRom.ROM_01)
        val next = RunningGame.fromDrives(null, null, "Other.2mg", null, current = running)
        assertEquals("Other.2mg", next?.bootDisk)
        assertEquals(IigsRom.ROM_01, next?.iigsRom)
    }

    @Test
    fun swappingAnotherGamesDisksInKeepsTheRunningGamesName() {
        // Witch King booted, then Rocky's Boots put in D1 and D2 without BOOT.
        val s = save(d1 = rockyDsk, d2 = rockyZip, title = "Fortress of the Witch King",
            boot = witchKing, disks = listOf(witchKing))
        assertEquals("Fortress of the Witch King", s.gameDisplayName)
    }

    @Test
    fun theGamesOwnDisksInTheDrivesKeepItsName() {
        // Ultima V asked for its Britannia disk in D1 and Underworld in D2.
        val disks = listOf("Ultima V Program.dsk", "Ultima V Britannia.dsk", "Ultima V Underworld.dsk")
        val s = save(d1 = disks[1], d2 = disks[2], title = "Ultima V", boot = disks[0], disks = disks)
        assertEquals("Ultima V", s.gameDisplayName)
    }

    @Test
    fun aGameRunningWithEveryDiskTakenOutIsStillNamed() {
        val s = save(title = "Choplifter", boot = "Choplifter.dsk", disks = listOf("Choplifter.dsk"))
        assertEquals("Choplifter", s.gameDisplayName)
        assertTrue(s.noDisksInDrives)
    }

    @Test
    fun withoutACardTheNameComesFromTheBootDisk() {
        val s = save(d1 = "Lode_Runner.dsk", boot = "Lode_Runner.dsk")
        assertEquals("Lode Runner", s.gameDisplayName)
    }

    @Test
    fun hardDiskGamesWork() {
        val s = save(hd = "Total Replay.hdv", title = "Total Replay", boot = "Total Replay.hdv",
            disks = listOf("Total Replay.hdv"))
        assertEquals("Total Replay", s.gameDisplayName)
        assertFalse(s.noDisksInDrives)
    }

    @Test
    fun olderSavesFallBackToTheirDisks() {
        assertEquals("Lode Runner", save(d1 = "Lode_Runner.dsk").gameDisplayName)
        // Only D2 had a disk: it used to say "Hard disk".
        assertEquals("Karateka", save(d2 = "Karateka.dsk").gameDisplayName)
        assertEquals("Total Replay", save(hd = "Total Replay.hdv").gameDisplayName)
    }

    @Test
    fun runningGameOwnsItsBootDiskAndCardDisks() {
        val g = RunningGame("Ultima V", "u5 program.dsk", null, setOf("u5 britannia.dsk"))
        assertTrue(g.owns("u5 program.dsk"))
        assertTrue(g.owns("u5 britannia.dsk"))
        assertFalse(g.owns(rockyDsk))
        assertEquals("Ultima V", g.displayName)
        assertEquals("Lode Runner", RunningGame(null, "Lode_Runner.dsk", null).displayName)
    }

    // --- What BOOT / RESET / resume start ---

    private val ultima = RunningGame("Ultima V", "u5 program.dsk", "Ultima/u5 program.dsk",
        setOf("u5 program.dsk", "u5 britannia.dsk"))

    @Test
    fun resetWithTheGamesOwnDiskInD1KeepsItsCardTitle() {
        // Ultima V asked for Britannia in D1; RESET reboots it, still "Ultima V".
        val g = RunningGame.fromDrives(null, null, "u5 britannia.dsk", "Ultima/u5 britannia.dsk", ultima)
        assertEquals(ultima, g)
    }

    @Test
    fun resetWithAnotherGamesDiskInD1StartsThatGame() {
        val g = RunningGame.fromDrives(null, null, rockyDsk, "Edu/$rockyDsk", ultima)
        assertEquals(RunningGame(null, rockyDsk, "Edu/$rockyDsk"), g)
        assertEquals("Rocky's Boots 4.0 (4am crack)", g?.displayName)
    }

    @Test
    fun theHardDiskBootsBeforeD1() {
        val g = RunningGame.fromDrives("Total Replay.hdv", "Total Replay.hdv", rockyDsk, null, null)
        assertEquals("Total Replay.hdv", g?.bootDisk)
    }

    @Test
    fun nothingInTheDrivesIsNothingToBoot() {
        assertEquals(null, RunningGame.fromDrives(null, null, null, null, ultima))
    }

    @Test
    fun resumeRunsTheGameTheSaveWasMadeFrom() {
        // Saved mid-game with Rocky's Boots swapped into D1: resume is still Witch King.
        val s = save(d1 = rockyDsk, title = "Fortress of the Witch King", boot = witchKing, disks = listOf(witchKing))
        val g = RunningGame.fromBookmark(s) { error("not used: the save knows its game") }
        assertEquals(RunningGame("Fortress of the Witch King", witchKing, null, setOf(witchKing)), g)
    }

    @Test
    fun anOlderSaveWithoutAGameFallsBackToTheDrives() {
        val fallback = RunningGame(null, "Lode_Runner.dsk", null)
        assertEquals(fallback, RunningGame.fromBookmark(save(d1 = "Lode_Runner.dsk")) { fallback })
    }
}
