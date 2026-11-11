package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.OrbSlots.D1
import com.rainbowdev.pocket.core.OrbSlots.D2
import com.rainbowdev.pocket.core.OrbSlots.HD
import com.rainbowdev.pocket.media.DiskFolderAccess
import com.rainbowdev.pocket.media.DiskSlotManager
import com.rainbowdev.pocket.media.DiskSnapshots
import com.rainbowdev.pocket.media.FakeDiskFolder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class SaveStateDiskExporterTest {

    private val hash1 = "a".repeat(64)
    private val hash2 = "b".repeat(64)

    @Test
    fun stateWithoutRecordedPathCannotExport() {
        val old = GameBookmark(media = mapOf(D1.id to SavedMedium("Game.dsk", "content://x", hash1, path = null)))
        assertFalse(SaveStateDiskExporter.canExport(old))
    }

    @Test
    fun stateWithoutDiskCopyCannotExport() {
        val old = GameBookmark(media = mapOf(D1.id to SavedMedium("Game.dsk", "content://x", hash = null, path = "Game.dsk")))
        assertFalse(SaveStateDiskExporter.canExport(old))
    }

    @Test
    fun everyDiskNeedsAPathAndCopy() {
        val partial = GameBookmark(media = mapOf(
            D1.id to SavedMedium("A.dsk", "content://x", hash1, "Games/A.dsk"),
            D2.id to SavedMedium("B.dsk", "content://y", hash2, path = null)
        ))
        assertNull(SaveStateDiskExporter.itemsFor(partial))
    }

    @Test
    fun itemsKeepSubfolderAndName() {
        val bookmark = GameBookmark(media = mapOf(
            D1.id to SavedMedium("A.dsk", "content://x", hash1, "Games/Ultima/A.dsk"),
            D2.id to SavedMedium("B.dsk", "content://y", hash2, "B.dsk")
        ))
        val items = SaveStateDiskExporter.itemsFor(bookmark)!!
        assertTrue(SaveStateDiskExporter.canExport(bookmark))
        assertEquals(listOf("Games", "Ultima"), items[0].folders)
        assertEquals("A.dsk", items[0].fileName)
        assertEquals(emptyList<String>(), items[1].folders)
        assertEquals("B.dsk", items[1].fileName)
    }

    @Test
    fun hardDiskOnlyStateExportsJustTheHardDisk() {
        val bookmark = GameBookmark(media = mapOf(
            HD.id to SavedMedium("Nox_Archaist.hdv", "content://h", hash1, "Games/Nox_Archaist.hdv")
        ))
        assertNull(bookmark.media[D1.id])
        assertEquals("Nox Archaist", bookmark.gameDisplayName)
        val items = SaveStateDiskExporter.itemsFor(bookmark)!!
        assertEquals(1, items.size)
        assertEquals("Nox_Archaist.hdv", items[0].fileName)
    }

    @Test
    fun floppyStateStillNamedAfterD1() {
        val bookmark = GameBookmark(media = mapOf(
            D1.id to SavedMedium("Lode_Runner.dsk", "content://x", hash1, path = null),
            HD.id to SavedMedium("Other.hdv", uri = null, hash = hash2, path = null)
        ))
        assertEquals("Lode Runner", bookmark.gameDisplayName)
    }

    // --- check() and export() against an in-memory disk folder ---

    @get:Rule
    val temp = TemporaryFolder()

    private val root = FakeDiskFolder()
    private var access: DiskFolderAccess = DiskFolderAccess.Ready(root)
    private val exporter by lazy {
        SaveStateDiskExporter({ access }, DiskSnapshots { File(temp.root, it) })
    }

    /** Stores [bytes] as a save state's disk copy and returns its item. */
    private fun snapshot(path: String, bytes: ByteArray): SaveStateDiskExporter.Item {
        val hash = DiskSlotManager.sha256(bytes.inputStream())
        File(temp.root, hash).writeBytes(bytes)
        return SaveStateDiskExporter.Item(path, hash)
    }

    private fun twoDiskBookmark(a: SaveStateDiskExporter.Item, b: SaveStateDiskExporter.Item) = GameBookmark(media = mapOf(
        D1.id to SavedMedium(a.fileName, "content://x", a.hash, a.path),
        D2.id to SavedMedium(b.fileName, "content://y", b.hash, b.path)
    ))

    @Test
    fun noFolderChosenIsReported() {
        access = DiskFolderAccess.NotChosen
        val check = exporter.check(twoDiskBookmark(snapshot("A.dsk", byteArrayOf(1)), snapshot("B.dsk", byteArrayOf(2))))
        assertEquals(SaveStateDiskExporter.Check.Problem("Choose a library folder first."), check)
        assertEquals(
            SaveStateDiskExporter.Result.Problem("Choose a library folder first."),
            exporter.export(listOf(snapshot("A.dsk", byteArrayOf(1))))
        )
    }

    @Test
    fun unreachableFolderAsksToChooseItAgain() {
        access = DiskFolderAccess.Unreachable
        assertEquals(
            SaveStateDiskExporter.Result.Problem(NO_ACCESS),
            exporter.export(listOf(snapshot("A.dsk", byteArrayOf(1))))
        )
    }

    @Test
    fun checkListsWhatWouldBeReplacedAndChangesNothing() {
        val a = snapshot("Games/A.dsk", byteArrayOf(1))
        val b = snapshot("Games/B.dsk", byteArrayOf(2))
        root.add("Games/A.dsk")
        val check = exporter.check(twoDiskBookmark(a, b)) as SaveStateDiskExporter.Check.Ready
        assertEquals(listOf(a, b), check.items)
        assertEquals(listOf("Games/A.dsk"), check.existing)
        assertEquals(setOf("Games", "Games/A.dsk"), root.paths)
    }

    @Test
    fun checkWithMissingSubfolderReplacesNothing() {
        val check = exporter.check(
            twoDiskBookmark(snapshot("Games/Ultima/A.dsk", byteArrayOf(1)), snapshot("B.dsk", byteArrayOf(2)))
        ) as SaveStateDiskExporter.Check.Ready
        assertEquals(emptyList<String>(), check.existing)
        assertTrue(root.paths.isEmpty())
    }

    @Test
    fun exportCreatesSubfoldersAndWritesTheCopies() {
        val result = exporter.export(
            listOf(snapshot("Games/Ultima/A.dsk", byteArrayOf(1, 2, 3)), snapshot("B.dsk", byteArrayOf(4)))
        )
        assertEquals(SaveStateDiskExporter.Result.Saved(2), result)
        assertArrayEquals(byteArrayOf(1, 2, 3), root.bytes("Games/Ultima/A.dsk"))
        assertArrayEquals(byteArrayOf(4), root.bytes("B.dsk"))
    }

    @Test
    fun exportReplacesTheWholeOfAnExistingDisk() {
        root.add("A.dsk")
        root.openTruncating(root.idOf("A.dsk")).use { it.write(ByteArray(140) { 9 }) }
        assertEquals(
            SaveStateDiskExporter.Result.Saved(1),
            exporter.export(listOf(snapshot("A.dsk", byteArrayOf(1, 2))))
        )
        assertArrayEquals(byteArrayOf(1, 2), root.bytes("A.dsk"))
    }

    @Test
    fun damagedCopyIsSkippedAndTheRestStillSaved() {
        val good = snapshot("A.dsk", byteArrayOf(1))
        val bad = snapshot("B.dsk", byteArrayOf(2))
        File(temp.root, bad.hash).writeBytes(byteArrayOf(99))
        val missing = SaveStateDiskExporter.Item("C.dsk", "c".repeat(64))
        val result = exporter.export(listOf(good, bad, missing))
        assertEquals(
            SaveStateDiskExporter.Result.Problem(
                "Saved 1 of 3 disks.\n" +
                    "This save state's copy of B.dsk is missing or damaged.\n" +
                    "This save state's copy of C.dsk is missing or damaged."
            ),
            result
        )
        assertEquals(setOf("A.dsk"), root.paths)
    }

    @Test
    fun fileInTheWayOfASubfolderIsReported() {
        root.add("Games")
        assertEquals(
            SaveStateDiskExporter.Result.Problem("Couldn't create folder \"Games\"."),
            exporter.export(listOf(snapshot("Games/A.dsk", byteArrayOf(1))))
        )
    }

    @Test
    fun folderInTheWayOfTheDiskIsReported() {
        root.add("A.dsk/")
        assertEquals(
            SaveStateDiskExporter.Result.Problem("Couldn't save A.dsk."),
            exporter.export(listOf(snapshot("A.dsk", byteArrayOf(1))))
        )
    }

    @Test
    fun outOfSpaceRemovesTheHalfWrittenNewFile() {
        root.writeFailure = IOException("write failed", IOException("ENOSPC (No space left on device)"))
        assertEquals(
            SaveStateDiskExporter.Result.Problem("Not enough space to save A.dsk."),
            exporter.export(listOf(snapshot("A.dsk", byteArrayOf(1))))
        )
        assertTrue(root.paths.isEmpty())
    }

    @Test
    fun failedWriteLeavesAnExistingFileInPlace() {
        root.add("A.dsk")
        root.writeFailure = IOException("broken pipe")
        assertEquals(
            SaveStateDiskExporter.Result.Problem("Couldn't save A.dsk."),
            exporter.export(listOf(snapshot("A.dsk", byteArrayOf(1))))
        )
        assertEquals(setOf("A.dsk"), root.paths)
    }

    @Test
    fun lostPermissionMidExportAsksToChooseTheFolderAgain() {
        root.writeFailure = SecurityException("revoked")
        assertEquals(
            SaveStateDiskExporter.Result.Problem(NO_ACCESS),
            exporter.export(listOf(snapshot("A.dsk", byteArrayOf(1))))
        )
        assertTrue(root.paths.isEmpty())
    }

    private companion object {
        const val NO_ACCESS = "Can't reach your library folder. Choose it again in LIBRARY."
    }
}
