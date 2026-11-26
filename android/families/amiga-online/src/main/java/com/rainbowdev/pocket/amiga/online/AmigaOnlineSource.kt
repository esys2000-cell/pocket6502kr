package com.rainbowdev.pocket.amiga.online

import com.rainbowdev.pocket.amiga.AmigaSlots
import com.rainbowdev.pocket.online.LetterShelves
import com.rainbowdev.pocket.online.OnlineEntry
import com.rainbowdev.pocket.online.OnlineMedia
import com.rainbowdev.pocket.online.OnlineSource
import java.net.URLEncoder

/**
 * The Amiga's online games, listed from our index of two sites
 * ([AmigaOnlineIndex]): the top lists the letters, a letter its games. A
 * game has a row for each way it comes, its main download, with ⬇ straight
 * away: its floppies ("A-Train · Maxis + Artdink + Ocean", A500 Archive's
 * zip) and its WHDLoad game ("A-Train", WHDownload's `.lha`), told apart by
 * the file type the browser shows; its other downloads (another release, a
 * language, a 512 KB version: "De") are in one more row, "A-Train · other
 * versions (2)", which opens to them. ⬇ downloads from the site: an A500 Archive zip,
 * which the shared engine unpacks into the folder, or a WHDLoad `.lha`.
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
        is AmigaOnlinePlace.Shelf -> games.filter { LetterShelves.of(it.title) == place.name }.flatMap(::rows)
        is AmigaOnlinePlace.OtherVersions -> others(place.game)
    }

    /** A game's rows on its letter: its main floppy and its main WHDLoad version, each titled; then its others, if any. */
    private fun rows(game: AmigaOnlineIndex.Game): List<OnlineEntry<AmigaOnlinePlace>> {
        val main = listOfNotNull(game.floppy.firstOrNull()?.let(::file), game.whdload.firstOrNull()?.let(::file))
            .map { it.copy(shown = listOf(game.title, it.shown).filter(String::isNotEmpty).joinToString(" · ")) }
        val others = game.downloads - main.size
        return if (others == 0) main else main + OnlineEntry.Place("${game.title} · other versions ($others)", AmigaOnlinePlace.OtherVersions(game))
    }

    /**
     * A game's downloads but its main ones: its other floppy releases, then its
     * other WHDLoad versions, each by what sets it apart (its crackers, its
     * version), else its file's name.
     */
    private fun others(game: AmigaOnlineIndex.Game): List<OnlineEntry.File> =
        (game.floppy.drop(1).map(::file) + game.whdload.drop(1).map(::file))
            .map { if (it.shown.isEmpty()) it.copy(shown = it.name.substringBeforeLast('.')) else it }

    private fun file(floppy: AmigaOnlineIndex.Floppy) =
        OnlineEntry.File(floppy.zip, A500A_GAMES + escaped(floppy.zip), floppy.credits.orEmpty())

    private fun file(whd: AmigaOnlineIndex.Whdload) =
        OnlineEntry.File(whd.file.substringAfterLast('/'), WHDOWNLOAD + whd.file.split('/').joinToString("/", transform = ::escaped),
            whd.version.orEmpty())

    companion object {
        const val A500A_GAMES = "https://amiga500archive.com/files/games/"
        const val WHDOWNLOAD = "https://www.whdownload.com/"


        private fun escaped(part: String) = URLEncoder.encode(part, "UTF-8").replace("+", "%20")

        /** The library the app's online flavour has: the index shipped with it. */
        val LIBRARY by lazy { AmigaOnlineSource(AmigaOnlineIndex::bundled) }
    }
}

/** Where the Amiga library is: its top, a letter's shelf, or one game's other versions. */
sealed interface AmigaOnlinePlace {
    data object Top : AmigaOnlinePlace
    data class Shelf(val name: String) : AmigaOnlinePlace
    data class OtherVersions(val game: AmigaOnlineIndex.Game) : AmigaOnlinePlace
}
