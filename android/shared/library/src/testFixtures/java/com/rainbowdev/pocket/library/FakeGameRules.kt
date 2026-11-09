package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.KitRom
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbRom
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.media.DiskNaming
import java.io.InputStream
import java.nio.channels.FileChannel

/**
 * A family's game rules whose every answer says whose they are, [who]:
 * every game is of [home], a catalog's [machine] names it, and [roms] are
 * each group's. Its naming takes every name it's given as one game, so names
 * it shouldn't get would show.
 */
class FakeGameRules(
    private val who: String,
    private val home: ModelGroup,
    private val machine: String,
    private val roms: Map<ModelGroup, List<RomChoice>>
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
    override fun group(id: String) = home.takeIf { it.id == id }
    override fun groupBySize(fileName: String, size: Long) = home
    override fun groupByContents(fileName: String, channel: FileChannel) = home
    override fun romChoices(group: ModelGroup) = roms[group].orEmpty()
    override fun romFile(choice: RomChoice) = "$who.rom"
    override fun startProblem(fileName: String, open: () -> InputStream) = who
}

/** The Orb's games: of the Marks, with the Grand's ROMs. */
val ORB_GAMES = FakeGameRules("orb", OrbModel.MARK_GROUP, "Mark", mapOf(OrbModel.GRAND_GROUP to OrbRom.entries))

/** The Kit's games, with its ROM. */
val KIT_GAMES = FakeGameRules("kit", KitModel.GROUP, "Kit", mapOf(KitModel.GROUP to listOf(KitRom)))
