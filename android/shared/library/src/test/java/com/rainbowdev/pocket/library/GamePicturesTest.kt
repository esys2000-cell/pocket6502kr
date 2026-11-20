package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.KitSlots
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.media.DiskPlace
import com.rainbowdev.pocket.media.FakeDiskFolder
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** SET AS PICTURE finding a disk's card, in an app with the Orb and the Kit. */
class GamePicturesTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val slots = OrbSlots.ALL + KitSlots.ALL
    private val rules = CombinedGameRules(
        listOf(
            CombinedGameRules.Family(ORB_GAMES, OrbSlots.ALL, OrbModel.CATALOG.groups),
            CombinedGameRules.Family(KIT_GAMES, KitSlots.ALL, KitModel.CATALOG.groups)
        )
    )
    private val docs = FakeDiskFolder("Games/Lode.dsk", "Games/Blocks.kit", "Games/notes.txt", "Zips/Gems.zip")
    private val store by lazy {
        LibraryStore(
            temp.root,
            SnapshotCodec(listOf(FormatUpgrade.unchanged(SnapshotCodec.UNVERSIONED))),
            ProgramReaders(listOf(OrbPrograms))
        )
    }

    private fun find(path: String) = GamePictures.find(docs, path, DiskCatalog(emptyMap(), emptyMap()), store, rules, TEST_ROM_CHOICES, OrbModel.CATALOG, slots)

    private fun disksOf(lookup: GamePictures.Lookup) =
        (lookup as GamePictures.Lookup.Found).target.game.presentDisks.map { it.fileName }

    /** Any of the app's drives' files is a game: the Kit's cartridge as the Orb's floppy. */
    @Test
    fun aGameIsAFileOneOfTheAppsDrivesTakes() {
        assertEquals(listOf("Lode.dsk"), disksOf(find("Games/Lode.dsk")))
        assertEquals(listOf("Blocks.kit"), disksOf(find("Games/Blocks.kit")))
        assertEquals(GamePictures.Lookup.Problem("This file isn't in your library folder"), find("Games/notes.txt"))
    }

    /** A built folder's zip is the family's of the disk its listing read inside. */
    @Test
    fun aZipsCardIsItsDisksFamilys() {
        val zips = DiskPlace.root(docs).inside("Zips", docs.idOf("Zips"))
        assertEquals(OrbModel.MARK_GROUP, gameOf(find("Zips/Gems.zip")).group)
        store.saveSnapshot(zips.libraryKey, LibraryStore.Snapshot(
            files = listOf("Gems.zip" to docs.idOf("Zips/Gems.zip")), folders = emptyList(), folderModified = 0, builtAt = 0,
            zipDisks = mapOf("Gems.zip" to "Gems.kit")
        ))
        assertEquals(KitModel.GROUP, gameOf(find("Zips/Gems.zip")).group)
    }

    private fun gameOf(lookup: GamePictures.Lookup) = (lookup as GamePictures.Lookup.Found).target.game
}
