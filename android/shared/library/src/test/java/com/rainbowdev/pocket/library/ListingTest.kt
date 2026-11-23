package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.media.DiskPlace
import com.rainbowdev.pocket.media.FakeDiskFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A folder's plain list (Listing) and where its ".." goes (DiskPlace.hasParent). */
class ListingTest {
    private val docs = FakeDiskFolder("Games/Ultima/u1.dsk", "lode.dsk")
    private val top = DiskPlace.root(docs)
    private val games = top.inside("Games", docs.idOf("Games"))
    private val ultima = games.inside("Ultima", docs.idOf("Games/Ultima"))

    @Test
    fun onlyTheTopFolderHasNoParent() {
        assertFalse("the top has no ..", top.hasParent)
        assertTrue(games.hasParent)
        assertTrue(ultima.hasParent)
    }

    @Test
    fun aFilesPathIsItsListingsFolders() {
        assertEquals("Games/Ultima/u1.dsk", Listing(ultima, emptyList(), emptyList()).pathOf("u1.dsk"))
        assertEquals("lode.dsk", Listing(top, emptyList(), emptyList()).pathOf("lode.dsk"))
        assertNull("no name, no path", Listing(top, emptyList(), emptyList()).pathOf(""))
    }
}
