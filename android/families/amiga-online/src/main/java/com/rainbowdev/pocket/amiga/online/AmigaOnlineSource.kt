package com.rainbowdev.pocket.amiga.online

import com.rainbowdev.pocket.amiga.AmigaSlots
import com.rainbowdev.pocket.online.LetterShelves
import com.rainbowdev.pocket.online.OnlineEntry
import com.rainbowdev.pocket.online.OnlineMedia
import com.rainbowdev.pocket.online.OnlineSource
import java.net.URLEncoder

/**
 * The Amiga's online games, listed from our index of two sites
 * ([AmigaOnlineIndex]): the top lists the letters, a letter its games, and a
 * game with several downloads has a place of its own, each row its medium,
 * version and site: "FLOPPY · Maxis + Artdink + Ocean · A500 Archive",
 * "WHDLOAD · De · WHDownload". ⬇ downloads from the site: an A500 Archive
 * zip, which the shared engine unpacks into the folder, or a WHDLoad `.lha`.
 */
class AmigaOnlineSource(private val index: () -> AmigaOnlineIndex) : OnlineSource<AmigaOnlinePlace> {
    override val libraryName = "WHDownload + A500A (Amiga)"
    override val title = "AMIGA"
    override val siteName = "WHDownload or Amiga 500 Archive"
    override val media = OnlineMedia(AmigaSlots.FORMATS, AmigaSlots.LARGEST_GAME_BYTES)
    override val top: AmigaOnlinePlace = AmigaOnlinePlace.Top

    private val games by lazy { index().games }

    override suspend fun list(place: AmigaOnlinePlace): List<OnlineEntry<AmigaOnlinePlace>> = when (place) {
        AmigaOnlinePlace.Top -> LetterShelves.filledBy(games.map { it.title }).map { OnlineEntry.Place(it, AmigaOnlinePlace.Shelf(it)) }
        is AmigaOnlinePlace.Shelf -> games.filter { LetterShelves.of(it.title) == place.name }.map(::entry)
        is AmigaOnlinePlace.Game -> files(place.game)
    }

    /** One download: the game's row, its title before what it is; several: a place listing them. */
    private fun entry(game: AmigaOnlineIndex.Game): OnlineEntry<AmigaOnlinePlace> =
        if (game.downloads == 1) {
            val file = files(game).single()
            file.copy(shown = "${game.title} · ${file.shown}")
        } else {
            OnlineEntry.Place("${game.title} (${game.downloads})", AmigaOnlinePlace.Game(game))
        }

    /** A game's downloads: its floppy releases, then its WHDLoad versions, the game's own first. */
    private fun files(game: AmigaOnlineIndex.Game): List<OnlineEntry.File> =
        game.floppy.map { floppy ->
            OnlineEntry.File(floppy.zip, A500A_GAMES + escaped(floppy.zip), shown(FLOPPY, floppy.credits, A500A))
        } + game.whdload.map { whd ->
            OnlineEntry.File(whd.file.substringAfterLast('/'), WHDOWNLOAD + whd.file.split('/').joinToString("/", transform = ::escaped),
                shown(WHDLOAD, whd.version, WHDOWNLOAD_NAME))
        }

    companion object {
        const val A500A_GAMES = "https://amiga500archive.com/files/games/"
        const val WHDOWNLOAD = "https://www.whdownload.com/"

        private const val FLOPPY = "FLOPPY"
        private const val WHDLOAD = "WHDLOAD"
        private const val A500A = "A500 Archive"
        private const val WHDOWNLOAD_NAME = "WHDownload"

        /** A download's row: its medium, what sets it apart (a version, the crackers), its site. */
        private fun shown(medium: String, detail: String?, site: String) = listOfNotNull(medium, detail, site).joinToString(" · ")

        private fun escaped(part: String) = URLEncoder.encode(part, "UTF-8").replace("+", "%20")

        /** The library the app's online flavour has: the index shipped with it. */
        val LIBRARY by lazy { AmigaOnlineSource(AmigaOnlineIndex::bundled) }
    }
}

/** Where the Amiga library is: its top, a letter's shelf, or one game's downloads. */
sealed interface AmigaOnlinePlace {
    data object Top : AmigaOnlinePlace
    data class Shelf(val name: String) : AmigaOnlinePlace
    data class Game(val game: AmigaOnlineIndex.Game) : AmigaOnlinePlace
}
