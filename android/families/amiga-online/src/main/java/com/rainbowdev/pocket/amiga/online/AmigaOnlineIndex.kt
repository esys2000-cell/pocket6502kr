package com.rainbowdev.pocket.amiga.online

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The Amiga's online games, WHDownload's and Amiga 500 Archive's as one
 * list, a game once with all its downloads: built from both sites by
 * tools/amiga/build_catalog.py (notes AMIGA_ONLINE_DESIGN.md), in title order.
 */
@Serializable
class AmigaOnlineIndex(val games: List<Game>) {
    /**
     * A game: its [title], its [floppy] downloads (A500 Archive's zips, by
     * name) and its [whdload] ones (WHDownload's `.lha` files, by path:
     * "games/A/ATrain_v1.2_1010.lha"), each its main one first.
     */
    @Serializable
    data class Game(
        val title: String,
        val floppy: List<String> = emptyList(),
        val whdload: List<String> = emptyList()
    ) {
        /** How many downloads it has, of both kinds. */
        val downloads: Int get() = floppy.size + whdload.size
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): AmigaOnlineIndex = json.decodeFromString(text)

        /** The index shipped with the app, in this module's resources. */
        fun bundled(): AmigaOnlineIndex =
            parse(checkNotNull(AmigaOnlineIndex::class.java.getResourceAsStream(RESOURCE)) { "no $RESOURCE" }
                .bufferedReader().use { it.readText() })

        private const val RESOURCE = "/amiga_online_index.json"
    }
}
