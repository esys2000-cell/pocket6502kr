package com.rainbowdev.pocket.amiga.online

import com.rainbowdev.pocket.amiga.AmigaModel
import com.rainbowdev.pocket.amiga.AmigaSlots
import com.rainbowdev.pocket.online.LetterShelves
import com.rainbowdev.pocket.online.OnlineEntry
import com.rainbowdev.pocket.online.OnlineMedia
import com.rainbowdev.pocket.online.OnlineSource
import java.net.URLEncoder

/**
 * The Amiga's online games, listed from our index of two sites
 * ([AmigaOnlineIndex]): the top lists the letters, a letter every download
 * of its games, each by its file's own name, the name it's saved under, a
 * game's files together: its floppies ("A-Train (Maxis + Artdink + Ocean)",
 * A500 Archive's zip), then its WHDLoad versions ("ATrain_v1.2_1010",
 * WHDownload's `.lha`), told apart by the file type the browser shows. ⬇
 * downloads from the site; the shared engine unpacks a zip into the folder.
 */
class AmigaOnlineSource(private val index: () -> AmigaOnlineIndex) : OnlineSource<AmigaOnlinePlace> {
    override val family = AmigaModel.FAMILY
    override val sites = listOf("WHDownload", "Amiga 500 Archive")
    override val title = "AMIGA"
    override val media = OnlineMedia(AmigaSlots.FORMATS, AmigaSlots.LARGEST_GAME_BYTES)
    override val top: AmigaOnlinePlace = AmigaOnlinePlace.Top

    private val games by lazy { index().games }

    override suspend fun list(place: AmigaOnlinePlace): List<OnlineEntry<AmigaOnlinePlace>> = when (place) {
        AmigaOnlinePlace.Top -> LetterShelves.filledBy(games.map { it.title }).map { OnlineEntry.Place(it, AmigaOnlinePlace.Shelf(it)) }
        is AmigaOnlinePlace.Shelf -> games.filter { LetterShelves.of(it.title) == place.name }.flatMap(::files)
    }

    /** A game's downloads: its floppy releases, then its WHDLoad versions, the game's own first. */
    private fun files(game: AmigaOnlineIndex.Game): List<OnlineEntry.File> =
        game.floppy.map { zip -> OnlineEntry.File(zip, A500A_GAMES + escaped(zip)) } +
            game.whdload.map { path -> OnlineEntry.File(path.substringAfterLast('/'), WHDOWNLOAD + path.split('/').joinToString("/", transform = ::escaped)) }

    companion object {
        const val A500A_GAMES = "https://amiga500archive.com/files/games/"
        const val WHDOWNLOAD = "https://www.whdownload.com/"

        private fun escaped(part: String) = URLEncoder.encode(part, "UTF-8").replace("+", "%20")

        /** The library the app's online flavour has: the index shipped with it. */
        val LIBRARY by lazy { AmigaOnlineSource(AmigaOnlineIndex::bundled) }
    }
}

/** Where the Amiga library is: its top, or a letter's shelf. */
sealed interface AmigaOnlinePlace {
    data object Top : AmigaOnlinePlace
    data class Shelf(val name: String) : AmigaOnlinePlace
}
