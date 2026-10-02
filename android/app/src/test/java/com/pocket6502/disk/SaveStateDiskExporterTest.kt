package com.pocket6502.disk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveStateDiskExporterTest {

    private val hash1 = "a".repeat(64)
    private val hash2 = "b".repeat(64)

    @Test
    fun stateWithoutRecordedPathCannotExport() {
        val old = GameBookmark(diskUri = "content://x", diskName = "Game.dsk", diskHash = hash1)
        assertFalse(SaveStateDiskExporter.canExport(old))
    }

    @Test
    fun stateWithoutDiskCopyCannotExport() {
        val old = GameBookmark(diskUri = "content://x", diskName = "Game.dsk", diskPath = "Game.dsk")
        assertFalse(SaveStateDiskExporter.canExport(old))
    }

    @Test
    fun everyDiskNeedsAPathAndCopy() {
        val partial = GameBookmark(
            diskUri = "content://x", diskName = "A.dsk", diskHash = hash1, diskPath = "Games/A.dsk",
            disk2Uri = "content://y", disk2Name = "B.dsk", disk2Hash = hash2
        )
        assertNull(SaveStateDiskExporter.itemsFor(partial))
    }

    @Test
    fun itemsKeepSubfolderAndName() {
        val bookmark = GameBookmark(
            diskUri = "content://x", diskName = "A.dsk", diskHash = hash1, diskPath = "Games/Ultima/A.dsk",
            disk2Uri = "content://y", disk2Name = "B.dsk", disk2Hash = hash2, disk2Path = "B.dsk"
        )
        val items = SaveStateDiskExporter.itemsFor(bookmark)!!
        assertTrue(SaveStateDiskExporter.canExport(bookmark))
        assertEquals(listOf("Games", "Ultima"), items[0].folders)
        assertEquals("A.dsk", items[0].fileName)
        assertEquals(emptyList<String>(), items[1].folders)
        assertEquals("B.dsk", items[1].fileName)
    }
}
