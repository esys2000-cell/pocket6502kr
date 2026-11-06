package com.pocket6502.disk.library

import android.content.Context
import com.pocket6502.roms.IigsRom
import org.json.JSONObject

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
        /** "IIgs" for Apple IIgs games (BOOT starts them on the IIgs); null for the Apple II. */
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
        val extra: Boolean = false,
        /**
         * The IIgs ROM its release only runs on (booted on both, it reached
         * the game on this one alone: tools/asimov/appleiigs/rom_test.py);
         * null when either does. ROM AUTO picks it.
         */
        val rom: IigsRom? = null,
        /**
         * Its release's file is damaged where it comes from (Asimov), in the
         * words its game page shows; null when it's fine.
         */
        val broken: String? = null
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
        /** The Apple II games, then the IIgs games. */
        val ASSETS = listOf("disk_catalog.json", "iigs_catalog.json")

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
                    extra = d.optBoolean("extra", false),
                    rom = IigsRom.fromLabel(d.optString("rom").ifEmpty { null }),
                    broken = d.optString("broken").ifEmpty { null }
                )
            }
            return DiskCatalog(games, disks)
        }

        /** Every catalog in [ASSETS] as one, each read with [read] (its text). */
        fun of(read: (asset: String) -> String): DiskCatalog =
            ASSETS.map { parse(read(it)) }.reduce(DiskCatalog::plus)

        /** Reads the catalogs from the app's assets. Slow: call it off the main thread. */
        fun load(context: Context): DiskCatalog = runCatching {
            of { asset -> context.assets.open(asset).bufferedReader().use { it.readText() } }
        }.getOrDefault(EMPTY)
    }
}
