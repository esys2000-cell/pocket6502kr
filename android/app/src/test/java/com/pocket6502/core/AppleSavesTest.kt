package com.pocket6502.core

import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.SavedMedium
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Apple save codec: 0.9.0's fixed drive fields in, a media list out. */
class AppleSavesTest {
    private val codec = AppleSaves.codec

    private fun old(vararg fields: Pair<String, Any>) =
        JSONObject().put("id", "s").apply { fields.forEach { (k, v) -> put(k, v) } }

    @Test
    fun emptyOldNamesAndLinksAreNoDisk() {
        val save = codec.decode(old("diskUri" to "", "diskName" to "", "hdHash" to "h"))
        assertEquals(listOf(HD), save.media.map { it.slot })
        assertFalse(save.noDisksInDrives)
    }

    @Test
    fun anOldDriveWithOnlyAHashStillComesBack() {
        val d2 = codec.decode(old("disk2Hash" to "h2")).medium(D2)!!
        assertNull(d2.name)
        assertNull(d2.uri)
        assertEquals("h2", d2.hash)
    }

    @Test
    fun anOldSaveWithNoDrivesHasNoMedia() {
        val save = codec.decode(old("gameTitle" to "Prince of Persia"))
        assertTrue(save.noDisksInDrives)
        assertEquals("Prince of Persia", save.gameDisplayName)
    }

    @Test
    fun aNewSaveKeepsEveryDriveAndItsOrder() {
        val save = GameBookmark(id = "n", media = listOf(
            SavedMedium(HD, "Total Replay.hdv", "content://h", "h", "HD/Total Replay.hdv"),
            SavedMedium(D1, "A.dsk", uri = null, hash = null, path = null, writeProtected = true)
        ))
        val written = codec.encode(save)
        assertFalse(written.has("diskName"))
        assertFalse("write protection is only written when on", written.getJSONArray("media").getJSONObject(0).has("writeProtected"))
        assertEquals(save, codec.decode(written))
    }
}
