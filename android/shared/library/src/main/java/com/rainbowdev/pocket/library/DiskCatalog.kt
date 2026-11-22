package com.rainbowdev.pocket.library

import android.content.Context
import com.rainbowdev.pocket.core.storage.StoredJson
import kotlinx.serialization.Serializable

/**
 * The checked list of Asimov disks: which game each disk file belongs to,
 * its label, set and whether it boots. Looked up by file name in lower case.
 * Shipped as one asset per machine ([ASSETS]: the Apple II games, built by
 * tools/asimov/appleii/build_catalog.py, and the IIgs games, by
 * tools/asimov/appleiigs/build_catalog.py), read as one catalog ([plus]).
 */
class DiskCatalog(
    val games: Map<String, Game>,
    val disks: Map<String, Disk>
) {
    data class Game(
        val id: String,
        val title: String,
        /** The games on a compilation disk, in order; empty for one game. */
        val contains: List<String> = emptyList(),
        /** The machine it runs on ("IIgs": [GameRules.groupNamed]); null for the family's usual one. */
        val machine: String? = null,
        /**
         * Names of the game's releases ("4am crack", "san inc pack · ProDOS",
         * "Release 3"): set n is releases[n - 1]. Empty when there's one.
         */
        val releases: List<String> = emptyList(),
        /**
         * The model it needs, as catalogs name models ([com.rainbowdev.pocket.core.MachineModel.catalogName]):
         * "130XE" for a 128K Atari game. It starts on it unless the player chose
         * one; null when any of its group's will do.
         */
        val model: String? = null
    ) {
        fun releaseName(set: Int?): String? = set?.let { releases.getOrNull(it - 1) }
    }

    data class Disk(
        /** The file name in lower case, as Asimov has it. */
        val fileName: String,
        val gameId: String,
        /** Which set (release) of disks it belongs to, when a game has several. */
        val set: Int? = null,
        val label: String? = null,
        val boot: Boolean = false,
        /** Not part of playing: a 4am work disk, docs, a spare copy. Never boots, never "missing". */
        val extra: Boolean = false,
        /**
         * The label of the ROM its release only runs on ([GameRules.romChoice]):
         * the IIgs's "01" when, booted on both, it reached the game on that one
         * alone (tools/asimov/appleiigs/rom_test.py); null when any will do.
         * ROM AUTO picks it.
         */
        val rom: String? = null
    )

    /** Every catalog disk of each game, in catalog order. */
    val disksByGame: Map<String, List<Disk>> by lazy { disks.values.groupBy { it.gameId } }

    fun disk(fileName: String): Disk? = disks[fileName.lowercase()]

    fun game(id: String): Game? = games[id]

    /**
     * Both catalogs as one. They're built apart, one per machine, so a disk
     * or a game in both would be a build mistake: it fails here (and in the
     * tests on the shipped assets) rather than one silently winning.
     */
    operator fun plus(other: DiskCatalog): DiskCatalog {
        val sharedGames = games.keys intersect other.games.keys
        val sharedDisks = disks.keys intersect other.disks.keys
        require(sharedGames.isEmpty() && sharedDisks.isEmpty()) {
            "Catalogs overlap: games ${sharedGames.take(5)}, disks ${sharedDisks.take(5)}"
        }
        return DiskCatalog(games + other.games, disks + other.disks)
    }

    companion object {
        val EMPTY = DiskCatalog(emptyMap(), emptyMap())

        fun parse(json: String): DiskCatalog = StoredJson.format.decodeFromString<StoredCatalog>(json).toCatalog()

        /** Every catalog in [assets] as one, each read with [read] (its text). */
        fun of(assets: List<String>, read: (asset: String) -> String): DiskCatalog =
            assets.map { parse(read(it)) }.fold(EMPTY, DiskCatalog::plus)

        /** Reads the [assets] catalogs from the app's assets. Slow: call it off the main thread. */
        fun load(context: Context, assets: List<String>): DiskCatalog = runCatching {
            of(assets) { asset -> context.assets.open(asset).bufferedReader().use { it.readText() } }
        }.getOrDefault(EMPTY)
    }
}

/** A catalog asset's JSON, key for key (its `version` and `source` aren't read). */
@Serializable
private class StoredCatalog(val games: Map<String, Game>, val disks: Map<String, Disk>) {
    @Serializable
    class Game(
        val title: String,
        val contains: List<String> = emptyList(),
        val machine: String? = null,
        val releases: List<String> = emptyList(),
        val model: String? = null
    )

    @Serializable
    class Disk(
        val game: String,
        val set: Int? = null,
        val label: String? = null,
        val boot: Boolean = false,
        val extra: Boolean = false,
        val rom: String? = null
    )

    fun toCatalog() = DiskCatalog(
        games = games.mapValues { (id, g) -> DiskCatalog.Game(id, g.title, g.contains, g.machine, g.releases, g.model) },
        disks = disks.entries.associate { (name, d) ->
            val key = name.lowercase()
            key to DiskCatalog.Disk(key, d.game, d.set, d.label, d.boot, d.extra, d.rom?.ifEmpty { null })
        }
    )
}
