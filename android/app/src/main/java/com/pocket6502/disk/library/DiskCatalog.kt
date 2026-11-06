package com.pocket6502.disk.library

import android.content.Context
import org.json.JSONObject

/**
 * The checked list of Asimov disks (assets/disk_catalog.json, built by
 * tools/asimov/appleii/build_catalog.py): which game each disk file belongs to, its
 * label, set and whether it boots. Looked up by file name in lower case.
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
        /** "IIgs" for Apple IIgs games, which this emulator can't run. */
        val machine: String? = null,
        /**
         * Names of the game's releases ("4am crack", "san inc pack · ProDOS",
         * "Release 3"): set n is releases[n - 1]. Empty when there's one.
         */
        val releases: List<String> = emptyList()
    ) {
        val isIIgs: Boolean get() = machine == "IIgs"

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
        val extra: Boolean = false
    )

    /** Every catalog disk of each game, in catalog order. */
    val disksByGame: Map<String, List<Disk>> by lazy { disks.values.groupBy { it.gameId } }

    fun disk(fileName: String): Disk? = disks[fileName.lowercase()]

    fun game(id: String): Game? = games[id]

    companion object {
        const val ASSET = "disk_catalog.json"

        val EMPTY = DiskCatalog(emptyMap(), emptyMap())

        fun parse(json: String): DiskCatalog {
            val root = JSONObject(json)
            val gamesJson = root.getJSONObject("games")
            val games = HashMap<String, Game>(gamesJson.length() * 2)
            for (id in gamesJson.keys()) {
                val g = gamesJson.getJSONObject(id)
                val contains = g.optJSONArray("contains")?.let { array ->
                    List(array.length()) { array.getString(it) }
                }.orEmpty()
                val releases = g.optJSONArray("releases")?.let { array ->
                    List(array.length()) { array.getString(it) }
                }.orEmpty()
                games[id] = Game(
                    id = id,
                    title = g.getString("title"),
                    contains = contains,
                    machine = if (g.has("machine")) g.getString("machine") else null,
                    releases = releases
                )
            }
            val disksJson = root.getJSONObject("disks")
            val disks = LinkedHashMap<String, Disk>(disksJson.length() * 2)
            for (name in disksJson.keys()) {
                val d = disksJson.getJSONObject(name)
                val key = name.lowercase()
                disks[key] = Disk(
                    fileName = key,
                    gameId = d.getString("game"),
                    set = if (d.has("set")) d.getInt("set") else null,
                    label = if (d.has("label")) d.getString("label") else null,
                    boot = d.optBoolean("boot", false),
                    extra = d.optBoolean("extra", false)
                )
            }
            return DiskCatalog(games, disks)
        }

        /** Reads the catalog from the app's assets. Slow: call it off the main thread. */
        fun load(context: Context): DiskCatalog = runCatching {
            context.assets.open(ASSET).bufferedReader().use { parse(it.readText()) }
        }.getOrDefault(EMPTY)
    }
}
