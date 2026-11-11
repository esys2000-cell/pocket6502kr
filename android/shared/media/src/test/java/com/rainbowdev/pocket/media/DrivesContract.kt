package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.MediaKind
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.SlotId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * What every [Drives] does, so the app's ([DiskSlotManagerContractTest]) and
 * the tests' fake ([FakeDrivesContractTest]) can't drift apart.
 */
abstract class DrivesContract {
    @get:Rule
    val temp = TemporaryFolder()

    /** Drives with [SLOTS]. */
    protected abstract val drives: Drives

    /** A user's file named [name] holding [bytes]; its URI. */
    protected abstract fun userFile(name: String, bytes: ByteArray = DISK): String

    /** A user's file named [name], bigger than [slot] takes; its URI. */
    protected abstract fun tooLargeFor(slot: MediaSlot, name: String): String

    /** The URI of a file named [name] that isn't there. */
    protected abstract fun missing(name: String): String

    private fun mount(drive: SlotId, name: String): String =
        userFile(name).also { drives.mount(it, drive, name, null) }

    @Test
    fun theyAreEveryDriveTheyWereGiven() {
        assertEquals(SLOTS, drives.slots)
    }

    @Test
    fun aStagedDiskIsInItsDriveOnceMounted() {
        val uri = userFile("Game.dsk")
        drives.stage(uri, D1, "Game.dsk").mount("Games/Game.dsk")
        assertTrue(drives.hasDisk(D1))
        assertEquals("Game.dsk", drives.fileName(D1))
        assertEquals("Games/Game.dsk", drives.folderPath(D1))
        assertEquals(uri, drives.sourceUri(D1))
        assertNotNull(drives.workingCopy(D1))
    }

    @Test
    fun anotherFamilysDriveTakesItsDisk() {
        mount(TAPE.id, "Run.tap")
        assertEquals("Run.tap", drives.fileName(TAPE.id))
    }

    @Test
    fun aMissingFileLeavesTheDriveAsItWas() {
        mount(D1, "Game.dsk")
        assertThrows(DiskUnavailableException::class.java) { drives.stage(missing("Gone.dsk"), D1, "Gone.dsk") }
        assertEquals("Game.dsk", drives.fileName(D1))
    }

    @Test
    fun aFileTooLargeForItsDriveIsRefused() {
        val uri = tooLargeFor(TAPE, "Long.tap")
        assertThrows(DiskTooLargeException::class.java) { drives.stage(uri, TAPE.id, "Long.tap") }
        assertFalse(drives.hasDisk(TAPE.id))
    }

    @Test
    fun aDiscardedDiskStaysOut() {
        drives.stage(userFile("Game.dsk"), D1, "Game.dsk").discard()
        assertFalse(drives.hasDisk(D1))
    }

    @Test
    fun ejectEmptiesTheDrive() {
        mount(D1, "Game.dsk")
        drives.eject(D1)
        assertFalse(drives.hasDisk(D1))
        assertNull(drives.fileName(D1))
        assertNull(drives.workingCopy(D1))
    }

    @Test
    fun anEmptyDriveCantBeWriteProtected() {
        assertFalse(drives.setWriteProtected(D1, true))
        assertFalse(drives.isWriteProtected(D1))
    }

    @Test
    fun writeProtectStaysWithTheDiskNotTheDrive() {
        mount(D1, "Game.dsk")
        assertTrue(drives.setWriteProtected(D1, true))
        assertTrue(drives.isWriteProtected(D1))
        mount(D1, "Other.dsk")
        assertFalse(drives.isWriteProtected(D1))
    }

    @Test
    fun aMovedDiskTakesItsWriteProtectAndSource() {
        val uri = mount(D1, "Game.dsk")
        drives.setWriteProtected(D1, true)
        assertTrue(drives.move(D1, D2))
        assertFalse(drives.hasDisk(D1))
        assertEquals("Game.dsk", drives.fileName(D2))
        assertTrue(drives.isWriteProtected(D2))
        assertEquals(uri, drives.sourceUri(D2))
    }

    @Test
    fun aDiskOnlyMovesFromAFullDriveToAnEmptyOne() {
        assertFalse(drives.move(D1, D2))
        mount(D1, "Game.dsk")
        mount(D2, "Other.dsk")
        assertFalse(drives.move(D1, D2))
        assertEquals("Game.dsk", drives.fileName(D1))
    }

    @Test
    fun aCopyWithNoSourceWritesBackNowhere() {
        val copy = temp.newFile("saved.dsk").apply { writeBytes(DISK) }
        drives.mountCopy(copy, D1, "Game.dsk", sourceUri = null, sourceHash = null, folderPath = null)
        assertEquals("Game.dsk", drives.fileName(D1))
        assertNull(drives.sourceUri(D1))
    }

    @Test
    fun aFileThatsGoneHasNoHash() {
        assertNull(drives.hashOf(missing("Gone.dsk")))
    }

    @Test
    fun theSameContentHasTheSameHash() {
        val hash = drives.hashOf(userFile("A.dsk"))
        assertNotNull(hash)
        assertEquals(hash, drives.hashOf(userFile("B.dsk")))
    }

    @Test
    fun everyDriveIsWrittenBack() {
        assertEquals(SLOTS.size, drives.writeBackAll().size)
    }

    companion object {
        val D1 = OrbSlots.D1.id
        val D2 = OrbSlots.D2.id

        /** Another family's drive. */
        val TAPE = MediaSlot(
            id = SlotId(90),
            kind = MediaKind.TAPE,
            label = "TAPE",
            formats = setOf("tap"),
            boots = true,
            hasLight = false,
            takesWriteProtect = false,
            maxBytes = 4096,
            filePrefix = "_tape",
            unnamedFile = "tape.tap"
        )

        val SLOTS = OrbSlots.ALL + TAPE

        val DISK = ByteArray(1024) { it.toByte() }
    }
}
