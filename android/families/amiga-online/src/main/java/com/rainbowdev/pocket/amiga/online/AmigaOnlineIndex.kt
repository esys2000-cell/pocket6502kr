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
    /** A game: its [title], its [floppy] releases (A500 Archive's) and its [whdload] versions (WHDownload's), each its main one first. */
    @Serializable
    data class Game(
        val title: String,
        val floppy: List<Floppy> = emptyList(),
        val whdload: List<Whdload> = emptyList()
    ) {
        /** How many downloads it has, of both kinds. */
        val downloads: Int get() = floppy.size + whdload.size
    }

    /** A zip of a release's disks on A500 Archive, [zip] its name; [credits] its makers and crackers. */
    @Serializable
    data class Floppy(val zip: String, val credits: String? = null)

    /** A WHDLoad install on WHDownload, at [file] ("games/A/ATrain_v1.2_1010.lha"); [version] its tags ("512 KB · De"), none for the game's own. */
    @Serializable
    data class Whdload(val file: String, val version: String? = null, val size: Long? = null)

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
