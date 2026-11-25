package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.library.LibraryStore.KeptClaim
import com.rainbowdev.pocket.library.LibraryStore.Recognized
import com.rainbowdev.pocket.library.LibraryStore.Snapshot
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** A folder's snapshot file: read as the builds before versions wrote it, and written key for key. */
class SnapshotCodecTest {

    /** A family whose unversioned files need no conversion. */
    private val codec = SnapshotCodec(listOf(FormatUpgrade.unchanged(SnapshotCodec.UNVERSIONED)))

    /** As LibraryStore wrote it before the format had a version: disk checks, one that found a group and one that didn't. */
    private val unversioned = """{"meta":{"key":"k","tree":"content://t","path":"Games/Orb"},
        "files":[{"n":"A.dsk","id":"1","s":143360},{"n":"B.po","id":"2"}],"folders":[{"n":"Sub","id":"3"}],
        "folderModified":5,"builtAt":6,"groupChecks":{"B.po":{"s":-1,"g":"orb_grand"},"A.dsk":{"s":143360}}}"""

    private val snapshot = Snapshot(
        files = listOf("A.dsk" to "1", "B.po" to "2"),
        folders = listOf("Sub" to "3"),
        folderModified = 5, builtAt = 6,
        treeUri = "content://t", path = listOf("Games", "Orb"),
        sizes = mapOf("A.dsk" to 143_360L),
        recognitions = mapOf("B.po" to Recognized(-1, listOf(KeptClaim("orb_grand", Certainty.BY_SIGNATURE))))
    )

    /**
     * 1 → 2: a disk check that found a group is that group's claim by
     * signature; one that found none is dropped, so the file is looked at again.
     */
    @Test
    fun anOlderFilesChecksAreReadAsRecognitions() {
        assertEquals(SnapshotCodec.FolderSnapshot("k", snapshot), codec.decode(unversioned))
    }

    @Test
    fun itsWrittenKeyForKeyWithItsVersion() {
        val written = Json.parseToJsonElement(codec.encode("k", snapshot)).jsonObject
        val expected = Json.parseToJsonElement(
            """{"meta":{"key":"k","tree":"content://t","path":"Games/Orb"},
            "files":[{"n":"A.dsk","id":"1","s":143360},{"n":"B.po","id":"2"}],"folders":[{"n":"Sub","id":"3"}],
            "folderModified":5,"builtAt":6,"recognitions":{"B.po":{"s":-1,"c":[{"g":"orb_grand","c":"signature"}]}},
            "schemaVersion":2}"""
        ).jsonObject
        assertEquals(expected, written)
    }

    @Test
    fun eachCertaintyIsKeptByItsWordAndReadBack() {
        val claims = Certainty.entries.map { KeptClaim("orb_mark", it) }
        val all = snapshot.copy(recognitions = mapOf("A.dsk" to Recognized(143_360L, claims)))
        val written = codec.encode("k", all)
        assertTrue("kept as words, not the enum's positions: $written", "\"extension\"" in written && "\"shape\"" in written)
        assertEquals(all, codec.decode(written).snapshot)
    }

    @Test
    fun aCertaintyALaterVersionAddedReadsAsTheLeastSure() {
        val later = codec.encode("k", snapshot).replace("\"signature\"", "\"by-a-later-rule\"")
        assertEquals(listOf(KeptClaim("orb_grand", Certainty.BY_EXTENSION)), codec.decode(later).snapshot.recognitions.getValue("B.po").claims)
    }

    /** A zip's disk is kept on its entry, so a file written before zips were read has none. */
    @Test
    fun aZipsDiskIsKeptWithIt() {
        val zipped = snapshot.copy(files = snapshot.files + ("C.zip" to "4"), zipDisks = mapOf("C.zip" to "C.hdv"))
        val written = codec.encode("k", zipped)
        assertTrue(""""n":"C.zip","id":"4","d":"C.hdv"""" in written)
        assertEquals(SnapshotCodec.FolderSnapshot("k", zipped), codec.decode(written))
    }

    @Test
    fun aFileWithoutItsFilesNamesIsntRead() {
        assertThrows(IllegalArgumentException::class.java) { codec.decode("""{"files":[{"id":"1"}]}""") }
    }
}
