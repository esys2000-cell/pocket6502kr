package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.media.DiskPlace
import com.rainbowdev.pocket.media.FakeDiskFolder
import com.rainbowdev.pocket.media.child
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DiskFolderEditorTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val docs = FakeDiskFolder(
        "Games/Ultima/u1.dsk", "Games/Ultima/u2.dsk", "Games/karateka.dsk", "Games/Empty/",
        "choplifter.dsk", "Other/"
    )
    private lateinit var store: LibraryStore
    private val tree = docs.treeUri
    private val root = DiskPlace.root(docs)

    /** Each card is one disk here: "card:" + its file name. */
    private val editor get() = DiskFolderEditor(store) { snapshot, _ -> snapshot.files.map { "card:" + it.first } }

    @Before
    fun setUp() {
        store = LibraryStore(
            temp.root,
            SnapshotCodec(listOf(FormatUpgrade.unchanged(SnapshotCodec.UNVERSIONED))),
            ORB_MACHINE_READERS
        )
    }

    private fun key(path: String) = LibraryStore.keyOf(tree, docs.idOf(path))

    /** [path] as the list shows it. */
    private fun child(path: String) = docs.child(docs.idOf(path.substringBeforeLast('/', "")), path.substringAfterLast('/'))!!

    /** The folder at [path], as the list shows it. */
    private fun place(path: String) = path.split('/').fold(root) { at, name -> at.inside(name, docs.idOf((at.path + name).joinToString("/"))) }

    private fun inDrive(drive: String, path: String) = DiskInUse(drive, path.substringAfterLast('/'), docs.uri(docs.idOf(path)))

    /** [path]'s cards as BUILD makes them, up to date: returns its key. */
    private fun build(path: String): String {
        val id = docs.idOf(path)
        val listed = docs.list(id)!!
        store.saveSnapshot(key(path), LibraryStore.Snapshot(
            files = listed.filter { !it.isDirectory }.map { it.name to it.documentId },
            folders = listed.filter { it.isDirectory }.map { it.name to it.documentId },
            folderModified = docs.lastModified(id),
            builtAt = 1,
            treeUri = tree,
            path = path.split('/').filter { it.isNotEmpty() }
        ))
        return key(path)
    }

    private fun picture(key: String, card: String) = store.pictureFile(key, card)

    private fun givePicture(key: String, card: String) =
        picture(key, card).apply { parentFile!!.mkdirs(); writeText("jpeg") }

    @Test
    fun aRenamedFoldersCardsEditsAndPicturesFollowItAndThoseOfFoldersInsideIt() = runBlocking {
        build("")
        val games = build("Games")
        val ultima = build("Games/Ultima")
        store.saveEdits(ultima, LibraryEdits(choices = mapOf("card:u1.dsk" to CardChoices(name = "Ultima I"))))
        givePicture(ultima, "card:u1.dsk")
        givePicture(games, "card:karateka.dsk")

        assertNull(editor.rename(child("Games"), "  Old Games ", root, inUse = emptyList()))

        assertTrue(docs.exists("Old Games/Ultima/u1.dsk"))
        assertNull(store.snapshot(games))
        assertNull(store.snapshot(ultima))
        assertFalse(picture(ultima, "card:u1.dsk").exists())

        val newUltima = key("Old Games/Ultima")
        val moved = store.snapshot(newUltima)!!
        assertEquals(listOf("Old Games", "Ultima"), moved.path)
        assertEquals(listOf("u1.dsk" to docs.idOf("Old Games/Ultima/u1.dsk"), "u2.dsk" to docs.idOf("Old Games/Ultima/u2.dsk")), moved.files)
        assertEquals("Ultima I", store.edits(newUltima).of("card:u1.dsk").name)
        assertTrue(picture(newUltima, "card:u1.dsk").exists())
        assertTrue(picture(key("Old Games"), "card:karateka.dsk").exists())
        assertEquals(listOf("Empty", "Ultima"), store.snapshot(key("Old Games"))!!.folders.map { it.first }.sorted())
    }

    /** The disk folder's own cards were up to date, so the rename made here offers no UPDATE. */
    @Test
    fun theShownFoldersListingTakesTheNewNameAndStaysUpToDate() = runBlocking {
        val top = build("")
        assertNull(editor.rename(child("Games"), "Old Games", root, inUse = emptyList()))
        val after = store.snapshot(top)!!
        assertEquals(listOf("Old Games" to docs.idOf("Old Games"), "Other" to docs.idOf("Other")), after.folders.sortedBy { it.first })
        assertEquals(docs.lastModified(docs.idOf("")), after.folderModified)
    }

    /** Cards that were already behind the folder still offer UPDATE afterwards. */
    @Test
    fun aListingAlreadyBehindTheFolderStaysBehind() = runBlocking {
        val top = build("")
        docs.add("new.dsk")
        docs.delete(docs.idOf("new.dsk"))
        val behind = store.snapshot(top)!!.folderModified
        assertNull(editor.rename(child("Other"), "Others", root, inUse = emptyList()))
        assertEquals(behind, store.snapshot(top)!!.folderModified)
    }

    @Test
    fun aFolderHoldingADriveDiskIsNotRenamedOrDeleted() = runBlocking {
        val games = build("Games/Ultima")
        val inUse = listOf(inDrive("D1", "Games/Ultima/u2.dsk"))
        val expected = "Games holds u2.dsk, which is in D1. Eject it first."
        assertEquals(expected, editor.rename(child("Games"), "Old Games", root, inUse))
        assertEquals(expected, editor.delete(listOf(child("choplifter.dsk"), child("Games")), root, inUse))
        assertTrue(docs.exists("Games/Ultima/u2.dsk"))
        assertTrue(docs.exists("choplifter.dsk"))
        assertNotNull(store.snapshot(games))
    }

    @Test
    fun aDriveDiskItselfIsNotDeleted() = runBlocking {
        val inUse = listOf(inDrive("D2", "choplifter.dsk"))
        assertEquals("choplifter.dsk is in D2. Eject it first.", editor.delete(listOf(child("choplifter.dsk")), root, inUse))
        assertTrue(docs.exists("choplifter.dsk"))
    }

    @Test
    fun aDriveDiskFromElsewhereDoesNotStopAnything() = runBlocking {
        val inUse = listOf(DiskInUse("D1", "u2.dsk", "content://other/document/root:Games/Ultima/u2.dsk"))
        assertNull(editor.delete(listOf(child("Games")), root, inUse))
        assertFalse(docs.exists("Games"))
    }

    @Test
    fun aNameTakenOrNotAllowedIsRefusedBeforeAnythingChanges() = runBlocking {
        assertEquals("Something here is already called OTHER", editor.rename(child("Games"), "OTHER", root, emptyList()))
        assertEquals("Something here is already called Choplifter.dsk", editor.rename(child("Games"), "Choplifter.dsk", root, emptyList()))
        assertNotNull(editor.rename(child("Games"), "a/b", root, emptyList()))
        assertTrue(docs.exists("Games"))
    }

    @Test
    fun theSameNameChangesNothing() = runBlocking {
        val games = build("Games")
        assertNull(editor.rename(child("Games"), " Games ", root, emptyList()))
        assertNotNull(store.snapshot(games))
    }

    @Test
    fun aRenameTheStorageRefusesKeepsTheRecords() = runBlocking {
        val games = build("Games")
        docs.refused += docs.idOf("Games")
        assertEquals("Couldn't rename Games", editor.rename(child("Games"), "Old Games", root, emptyList()))
        assertNotNull(store.snapshot(games))
    }

    @Test
    fun deletedFoldersRecordsGoAndTheShownFolderDropsDeletedDisks() = runBlocking {
        val top = build("")
        val games = build("Games")
        val ultima = build("Games/Ultima")
        val other = build("Other")
        givePicture(ultima, "card:u1.dsk")
        store.saveEdits(ultima, LibraryEdits(choices = mapOf("card:u1.dsk" to CardChoices(name = "Ultima I"))))

        assertNull(editor.delete(listOf(child("Games"), child("choplifter.dsk")), root, emptyList()))

        assertFalse(docs.exists("Games"))
        assertFalse(docs.exists("choplifter.dsk"))
        assertNull(store.snapshot(games))
        assertNull(store.snapshot(ultima))
        assertFalse(picture(ultima, "card:u1.dsk").exists())
        assertEquals(LibraryEdits(), store.edits(ultima))
        assertNotNull(store.snapshot(other))
        val after = store.snapshot(top)!!
        assertEquals(emptyList<Pair<String, String>>(), after.files)
        assertEquals(listOf("Other"), after.folders.map { it.first })
        assertEquals(docs.lastModified(docs.idOf("")), after.folderModified)
    }

    @Test
    fun aDeletedFilesRecordsGoAndSoDoesAHomeMadeCardLeftWithNoFile() = runBlocking {
        val games = build("Games")
        store.saveEdits(games, LibraryEdits(
            cards = mapOf("karateka.dsk" to "local:/k"),
            choices = mapOf("local:/k" to CardChoices(name = "Karate"), "lode" to CardChoices(name = "Lode Runner"))
        ))
        givePicture(games, "local:/k")

        assertNull(editor.delete(listOf(child("Games/karateka.dsk")), place("Games"), emptyList()))

        assertEquals("the card went with its only file; a catalog game's name stays",
            LibraryEdits(choices = mapOf("lode" to CardChoices(name = "Lode Runner"))), store.edits(games))
        assertFalse("its picture went too", picture(games, "local:/k").exists())
    }

    @Test
    fun aFolderWithNothingKeptForItsDeletedFileGetsNoEditsFile() = runBlocking {
        val games = build("Games")
        assertNull(editor.delete(listOf(child("Games/karateka.dsk")), place("Games"), emptyList()))
        assertFalse(java.io.File(temp.root, "").listFiles()!!.any { it.name.endsWith(".edits.json") })
        assertNotNull(store.snapshot(games))
    }

    @Test
    fun whatTheStorageWontDeleteIsSaidAndKeepsItsRecords() = runBlocking {
        val games = build("Games")
        docs.refused += docs.idOf("Games")
        assertEquals("Couldn't delete Games", editor.delete(listOf(child("Games"), child("Other")), root, emptyList()))
        assertNotNull(store.snapshot(games))
        assertFalse(docs.exists("Other"))
        docs.refused += docs.idOf("choplifter.dsk")
        assertEquals("Couldn't delete 2 of them", editor.delete(listOf(child("Games"), child("choplifter.dsk")), root, emptyList()))
    }

    @Test
    fun deleteAsksAboutWhatItWillDelete() {
        assertEquals("Delete choplifter.dsk?", DiskFolderEditor.deleteQuestion(listOf(child("choplifter.dsk"))))
        assertEquals("Delete the folder Games and everything in it?", DiskFolderEditor.deleteQuestion(listOf(child("Games"))))
        assertEquals("Delete 2 files?", DiskFolderEditor.deleteQuestion(listOf(child("choplifter.dsk"), child("Games/karateka.dsk"))))
        assertEquals(
            "Delete 1 file and 2 folders? Folders go with everything in them.",
            DiskFolderEditor.deleteQuestion(listOf(child("choplifter.dsk"), child("Games"), child("Other")))
        )
    }
}
