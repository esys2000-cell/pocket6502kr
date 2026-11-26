package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.media.DiskNaming
import java.io.InputStream

/**
 * A family's game rules whose every answer says whose they are, [who]:
 * every game is of [home], and a catalog's [machine] names it. Its naming takes every name it's given as one game, so names
 * it shouldn't get would show.
 */
class FakeGameRules(
    private val who: String,
    private val home: ModelGroup,
    private val machine: String,
    /** Every group its family has, which it knows by id. */
    private val groups: List<ModelGroup> = listOf(home)
) : GameRules {
    override val catalogAssets = listOf("$who.json")
    override val naming = object : DiskNaming {
        override fun groups(names: List<String>) = listOf(names.indices.toList())
        override fun displayTitle(fileName: String) = "$who title"
        override fun tags(fileName: String) = listOf(who)
        override fun diskLabel(fileName: String, gameFiles: List<String>) = who
        override fun orderKey(label: String?, fileName: String) = who
        override fun guessBoot(disks: List<Pair<String, String?>>) = who
        override fun disksToOffer(current: String, names: List<String>) = names
    }
    override fun gamesGroupFor(fileName: String) = home
    override fun groupNamed(machine: String) = home.takeIf { machine == this.machine }
    override fun group(id: String) = groups.firstOrNull { it.id == id }
    override fun startProblem(fileName: String, open: () -> InputStream) = who
}

/** The Orb's games: of the Marks. */
val ORB_GAMES = FakeGameRules("orb", OrbModel.MARK_GROUP, "Mark", OrbModel.CATALOG.groups)

/** The Kit's games. */
val KIT_GAMES = FakeGameRules("kit", KitModel.GROUP, "Kit")

/** The Orb's games, with a matcher that keeps every name apart, as names like "Gold _ 16K" and "Gold _ 32K" are. */
val ORB_GAMES_APART: GameRules = object : GameRules by ORB_GAMES {
    override val naming = object : DiskNaming by ORB_GAMES.naming {
        override fun groups(names: List<String>) = names.indices.map { listOf(it) }
    }
    override fun forFolder(folder: FolderFiles): GameRules = this
}

/** An app with the Orb and the Kit: which machine each file is for ([FileMachines]). */
val ORB_AND_KIT_FILES = FileMachines(
    listOf(FileMachines.Family(ORB_GAMES, OrbModel.CATALOG), FileMachines.Family(KIT_GAMES, KitModel.CATALOG))
)
