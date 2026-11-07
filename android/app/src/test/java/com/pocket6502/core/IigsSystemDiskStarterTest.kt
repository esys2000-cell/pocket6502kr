package com.pocket6502.core

import com.pocket6502.core.IigsSystemDiskStarter.Choice
import com.pocket6502.core.IigsSystemDiskStarter.Prepared
import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_1
import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_2
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class IigsSystemDiskStarterTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val drives = FakeDrives()

    /** The settings and the user's files, by URI. */
    private val store = object : SystemDiskStore {
        override var chosen: IigsSystemDisk.Ref? = null
        val kinds = mutableMapOf<String, IigsSystemDisk.Kind>()
        override fun kindOf(uri: String, name: String) = kinds[uri]
        override fun canOpen(uri: String) = uri in kinds
    }
    private val starter = IigsSystemDiskStarter(drives, store, AppLog.NONE, Dispatchers.Unconfined)
    private val system = IigsSystemDisk.Ref("content://games/System.po", "System.po", "GS/System.po")

    /** [name] in D1, its working copy a real disk image. */
    private fun gameInD1(name: String, image: ByteArray) {
        drives.insert(DRIVE_1, name)
        drives.workingCopies[DRIVE_1] = File(tmp.root, name).apply { writeBytes(image) }
    }

    @Test
    fun aGameThatStartsItselfIsLeftAlone() = runBlocking {
        gameInD1("Arkanoid.po", ProdosTestImages.prodos(1600, listOf("PRODOS")))
        store.chosen = system
        assertEquals(Prepared.Nothing, starter.prepareStart())
        assertTrue(drives.log.isEmpty())
    }

    @Test
    fun theSystemDiskGoesInD1AndTheGameToD2() = runBlocking {
        gameInD1("Gate.po", ProdosTestImages.needsSystemDisk())
        store.chosen = system
        drives.userFiles += system.uri
        assertEquals(Prepared.Moved, starter.prepareStart())
        assertEquals("System.po", drives.fileName(DRIVE_1))
        assertEquals("GS/System.po", drives.folderPath(DRIVE_1))
        assertEquals("Gate.po", drives.fileName(DRIVE_2))
        // Read before anything moves.
        assertEquals(listOf("stage 1 System.po", "move 1 2", "mount 1 System.po"), drives.log)
        assertEquals(DRIVE_2, starter.gameDrive())
    }

    @Test
    fun theGameIsInD1UnlessTheSystemDiskIsThereWithADiskInD2() {
        assertEquals(DRIVE_1, starter.gameDrive())             // nothing chosen, drives empty
        drives.insert(DRIVE_1, "System.po")
        drives.insert(DRIVE_2, "Gate.po")
        assertEquals(DRIVE_1, starter.gameDrive())             // no System disk chosen
        store.chosen = system
        assertEquals(DRIVE_2, starter.gameDrive())
        drives.eject(DRIVE_2)
        assertEquals(DRIVE_1, starter.gameDrive())             // GS/OS alone
        drives.insert(DRIVE_1, "Arkanoid.po")
        drives.insert(DRIVE_2, "Gate.po")
        assertEquals(DRIVE_1, starter.gameDrive())             // another disk in D1
    }

    @Test
    fun withNoSystemDiskChosenTheUserIsAsked() = runBlocking {
        gameInD1("Gate.po", ProdosTestImages.needsSystemDisk())
        assertEquals(Prepared.NoneChosen("Gate.po"), starter.prepareStart())
    }

    @Test
    fun aTakenD2LeavesTheDrivesAsTheyAre() = runBlocking {
        gameInD1("Gate.po", ProdosTestImages.needsSystemDisk())
        drives.insert(DRIVE_2, "Data.po")
        store.chosen = system
        assertEquals(Prepared.DriveTwoTaken, starter.prepareStart())
        assertEquals("Gate.po", drives.fileName(DRIVE_1))
    }

    @Test
    fun aSystemDiskGoneFromTheFolderIsMissing() = runBlocking {
        gameInD1("Gate.po", ProdosTestImages.needsSystemDisk())
        store.chosen = system
        assertEquals(Prepared.Missing("System.po", "Gate.po"), starter.prepareStart())
        assertEquals("Gate.po", drives.fileName(DRIVE_1))
    }

    @Test
    fun aFailedMountPutsTheGameBack() = runBlocking {
        gameInD1("Gate.po", ProdosTestImages.needsSystemDisk())
        store.chosen = system
        drives.userFiles += system.uri
        drives.failMount = true
        assertEquals(Prepared.Failed("System.po", "Gate.po"), starter.prepareStart())
        assertEquals("Gate.po", drives.fileName(DRIVE_1))
        assertFalse(drives.hasDisk(DRIVE_2))
    }

    @Test
    fun onlyAGsosDiskCanBeChosen() = runBlocking {
        store.kinds["content://games/Other.po"] = IigsSystemDisk.Kind.OTHER
        store.kinds[system.uri] = IigsSystemDisk.Kind.SYSTEM_DISK
        assertEquals(Choice.UNAVAILABLE, starter.choose("content://games/Gone.po", "Gone.po", null))
        assertEquals(Choice.NOT_GSOS, starter.choose("content://games/Other.po", "Other.po", null))
        assertNull(starter.chosen)
        assertEquals(Choice.CHOSEN, starter.choose(system.uri, system.name, system.folderPath))
        assertEquals(system, starter.chosen)
        assertTrue(starter.chosenIsThere())
        starter.clear()
        assertFalse(starter.chosenIsThere())
    }
}
