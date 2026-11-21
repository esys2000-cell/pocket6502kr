package com.rainbowdev.pocket.atari.online

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Atarimania's Atari 8-bit games with a download, as the online library
 * lists them: built from the site's game pages by
 * tools/atarimania/build_catalog.py (SHARED_MODULES_DESIGN.md 15.19), in
 * title order. Atarimania has no folders to browse, so this list is the
 * library.
 */
@Serializable
class AtarimaniaIndex(val games: List<Game>) {
    /** A game: its [title], [year] and [publisher] as its page has them, and its [downloads], each a dump zip's name. */
    @Serializable
    data class Game(
        val title: String,
        val year: String? = null,
        val publisher: String? = null,
        val downloads: List<String>
    )

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): AtarimaniaIndex = json.decodeFromString(text)

        /** The index shipped with the app, in this module's resources. */
        fun bundled(): AtarimaniaIndex =
            parse(checkNotNull(AtarimaniaIndex::class.java.getResourceAsStream(RESOURCE)) { "no $RESOURCE" }
                .bufferedReader().use { it.readText() })

        private const val RESOURCE = "/atarimania_index.json"
    }
}
