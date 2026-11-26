package com.rainbowdev.pocket.atari.online

import com.rainbowdev.pocket.atari.AtariModel
import com.rainbowdev.pocket.atari.AtariSlots
import com.rainbowdev.pocket.online.LetterShelves
import com.rainbowdev.pocket.online.OnlineEntry
import com.rainbowdev.pocket.online.OnlineMedia
import com.rainbowdev.pocket.online.OnlineSource
import java.net.URLEncoder

/**
 * Atarimania's Atari 8-bit games, listed from our index of them
 * ([AtarimaniaIndex]): the top lists the letters, a letter its games, and a
 * game with several downloads (versions, sets) has a place of its own.
 * ⬇ downloads a game's dump zip from the site, which the shared engine
 * unpacks into the folder.
 */
class AtarimaniaSource(private val index: () -> AtarimaniaIndex) : OnlineSource<AtarimaniaPlace> {
    override val family = AtariModel.FAMILY
    override val sites = listOf("Atarimania")
    override val title = "ATARIMANIA"
    override val media = OnlineMedia(AtariSlots.FORMATS, AtariSlots.LARGEST_BYTES)
    override val top: AtarimaniaPlace = AtarimaniaPlace.Top

    private val games by lazy { index().games }

    override suspend fun list(place: AtarimaniaPlace): List<OnlineEntry<AtarimaniaPlace>> = when (place) {
        AtarimaniaPlace.Top -> LetterShelves.filledBy(games.map { it.title }).map { OnlineEntry.Place(it, AtarimaniaPlace.Shelf(it)) }
        is AtarimaniaPlace.Shelf -> games.filter { LetterShelves.of(it.title) == place.name }.map(::entry)
        is AtarimaniaPlace.Game -> place.game.downloads.map { dump -> file(dump, release(dump)) }
    }

    /** One download: the game's row; several: a place listing them. */
    private fun entry(game: AtarimaniaIndex.Game): OnlineEntry<AtarimaniaPlace> {
        val shown = listOfNotNull(game.title, game.year, game.publisher).joinToString(" · ")
        return game.downloads.singleOrNull()?.let { file(it, shown) }
            ?: OnlineEntry.Place("$shown (${game.downloads.size})", AtarimaniaPlace.Game(game))
    }

    private fun file(dump: String, shown: String) =
        OnlineEntry.File(dump, DUMPS + URLEncoder.encode(dump, "UTF-8").replace("+", "%20"), shown)

    companion object {
        const val DUMPS = "https://www.atarimania.com/8bit/dumps/"

        /** A download as its version's name: "Elite_V1.01.zip" → "Elite V1.01". */
        fun release(dump: String): String = dump.removeSuffix(".zip").replace('_', ' ')

        /** The library the app's online flavour has: the index shipped with it. */
        val LIBRARY by lazy { AtarimaniaSource(AtarimaniaIndex::bundled) }
    }
}

/** Where the Atarimania library is: its top, a letter's shelf, or one game's downloads. */
sealed interface AtarimaniaPlace {
    data object Top : AtarimaniaPlace
    data class Shelf(val name: String) : AtarimaniaPlace
    data class Game(val game: AtarimaniaIndex.Game) : AtarimaniaPlace
}
