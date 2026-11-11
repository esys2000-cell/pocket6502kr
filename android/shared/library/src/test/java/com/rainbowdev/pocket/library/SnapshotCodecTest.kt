package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.library.LibraryStore.GroupCheck
import com.rainbowdev.pocket.library.LibraryStore.Snapshot
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** A folder's snapshot file: read as the builds before versions wrote it, and written the same way. */
class SnapshotCodecTest {

    /** A family whose unversioned files need no conversion. */
    private val codec = SnapshotCodec(listOf(FormatUpgrade.unchanged(SnapshotCodec.UNVERSIONED)))

    /** As LibraryStore wrote it before the format had a version. */
    private val unversioned = """{"meta":{"key":"k","tree":"content://t","path":"Games/Orb"},
        "files":[{"n":"A.dsk","id":"1","s":143360},{"n":"B.po","id":"2"}],"folders":[{"n":"Sub","id":"3"}],
        "folderModified":5,"builtAt":6,"groupChecks":{"B.po":{"s":-1,"g":"orb_grand"},"A.dsk":{"s":143360}}}"""

    private val snapshot = Snapshot(
        files = listOf("A.dsk" to "1", "B.po" to "2"),
        folders = listOf("Sub" to "3"),
        folderModified = 5, builtAt = 6,
        treeUri = "content://t", path = listOf("Games", "Orb"),
        sizes = mapOf("A.dsk" to 143_360L),
        groupChecks = mapOf("B.po" to GroupCheck(-1, "orb_grand"), "A.dsk" to GroupCheck(143_360L, null))
    )

    @Test
    fun anUnversionedFileIsRead() {
        assertEquals(SnapshotCodec.FolderSnapshot("k", snapshot), codec.decode(unversioned))
    }

    @Test
    fun itsWrittenKeyForKeyWithItsVersion() {
        val written = Json.parseToJsonElement(codec.encode("k", snapshot)).jsonObject
        val before = Json.parseToJsonElement(unversioned).jsonObject
        assertEquals(JsonObject(before + ("schemaVersion" to JsonPrimitive(SnapshotCodec.CURRENT_VERSION))), written)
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
