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
import org.junit.Test

/** A folder's snapshot file: read as the builds before versions wrote it, and written the same way. */
class SnapshotCodecTest {

    /** A family whose unversioned files need no conversion. */
    private val codec = SnapshotCodec(listOf(FormatUpgrade.unchanged(SnapshotCodec.UNVERSIONED)))

    /** As LibraryStore wrote it before the format had a version. */
    private val unversioned = """{"meta":{"key":"k","tree":"content://t","path":"Games/Apple"},
        "files":[{"n":"A.dsk","id":"1","s":143360},{"n":"B.po","id":"2"}],"folders":[{"n":"Sub","id":"3"}],
        "folderModified":5,"builtAt":6,"groupChecks":{"B.po":{"s":-1,"g":"apple_iigs"},"A.dsk":{"s":143360}}}"""

    private val snapshot = Snapshot(
        files = listOf("A.dsk" to "1", "B.po" to "2"),
        folders = listOf("Sub" to "3"),
        folderModified = 5, builtAt = 6,
        treeUri = "content://t", path = listOf("Games", "Apple"),
        sizes = mapOf("A.dsk" to 143_360L),
        groupChecks = mapOf("B.po" to GroupCheck(-1, "apple_iigs"), "A.dsk" to GroupCheck(143_360L, null))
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

    @Test
    fun aFileWithoutItsFilesNamesIsntRead() {
        assertThrows(IllegalArgumentException::class.java) { codec.decode("""{"files":[{"id":"1"}]}""") }
    }
}
