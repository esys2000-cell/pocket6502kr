package com.pocket6502.asimov

import com.rainbowdev.pocket.online.DownloadText
import com.rainbowdev.pocket.online.OnlineEntry
import com.rainbowdev.pocket.online.SavedDownload
import com.rainbowdev.pocket.online.SavedLines
import com.rainbowdev.pocket.online.ZipUnpack
import org.junit.Assert.assertEquals
import org.junit.Test

class AsimovSourceTest {
    private val url = AsimovSource.TOP_URL + "games/"

    /** The shape of the mirror's folder pages: sort links, a link up, and an absolute link in the footer. */
    private val page = """
        <a href="?C=N;O=D">Name</a> <a href="?C=M;O=A">Last modified</a>
        <a href="/ftp.apple.asimov.net/">Parent Directory</a>
        <a href="../">../</a>
        <a href="strategy/">strategy/</a>
        <a href="Board%20Games/">Board Games/</a>
        <a href="Karateka.dsk">Karateka.dsk</a>
        <a href="action.2img">action.2img</a>
        <a href="readme.txt">readme.txt</a>
        <a href="Choplifter.zip">Choplifter.zip</a>
        <a HREF="Total%20Replay.hdv.gz">Total Replay.hdv.gz</a>
        <a href="https://www.apple2.org.za/">apple2.org.za</a>
    """

    @Test
    fun aFolderPageListsItsFoldersThenTheFilesTheAppleTakes() {
        assertEquals(
            listOf(
                OnlineEntry.Place("Board Games", url + "Board%20Games/"),
                OnlineEntry.Place("strategy", url + "strategy/"),
                OnlineEntry.File("action.2img", url + "action.2img"),
                OnlineEntry.File("Choplifter.zip", url + "Choplifter.zip"),
                OnlineEntry.File("Karateka.dsk", url + "Karateka.dsk"),
                OnlineEntry.File("Total Replay.hdv.gz", url + "Total%20Replay.hdv.gz")
            ),
            AsimovSource.folder(url, page)
        )
    }

    @Test
    fun everyDiskTypeIsUnpackedAndOtherFilesArent() {
        val names = listOf("a.DSK", "b.do", "c.po", "d.nib", "e.woz", "f.2mg", "g.2img", "h.hdv", "readme.txt", "cover.png", "i.2mg.gz", "j.shk")
        assertEquals(
            listOf("a.DSK", "b.do", "c.po", "d.nib", "e.woz", "f.2mg", "g.2img", "h.hdv"),
            ZipUnpack.disks(names, AsimovSource.media)
        )
    }

    @Test
    fun aHardDiskIsUnpackedSoTheCatalogFindsIt() {
        // Asimov's gs/games/collections/ActionGames.zip; the IIgs catalog lists "Action Games.hdv".
        assertEquals(listOf("Action Games.hdv"), ZipUnpack.disks(ZipUnpack.fileNames(listOf("Action Games.hdv")), AsimovSource.media))
    }

    @Test
    fun aShrinkItArchiveIsNamedAsOneTheAppCantOpen() {
        // Asimov's gs/games/adventure/Shipwrecked.zip.
        val shipwrecked = SavedDownload.ZipWithoutDisks(listOf("Shipwrecked.SHK", "readme.txt"))
        assertEquals(
            SavedLines("No disks the app can use. Contents:", listOf("Shipwrecked.SHK (ShrinkIt: can't be opened)", "readme.txt")),
            DownloadText.savedLines(shipwrecked, "Shipwrecked.zip", AsimovSource.media)
        )
    }
}
