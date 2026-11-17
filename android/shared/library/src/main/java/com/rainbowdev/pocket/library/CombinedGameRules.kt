package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.DiskNames
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.bootSlotFor
import com.rainbowdev.pocket.media.DiskNaming
import java.io.InputStream
import java.nio.channels.FileChannel

/**
 * Several families' [GameRules] as one, for an app with them all. A file is
 * the family's whose booting drive takes its disk ([disks]; a zip's is only
 * known by reading it, see [forDisks]), else the first family's; a
 * model group or ROM is the family's that has it; a catalog's machine or a
 * kept group id is the first family's that knows it. One family's disks are
 * grouped, labelled and offered only among its own.
 */
class CombinedGameRules(
    private val families: List<Family>,
    private val disks: DiskNames = DiskNames.BY_NAME
) : GameRules {

    /** One family's rules, its drives (which say which files are its) and its model groups. */
    class Family(val rules: GameRules, val slots: List<MediaSlot>, val groups: List<ModelGroup>)

    init {
        require(families.isNotEmpty()) { "No families" }
        val ids = families.flatMap { family -> family.groups.map { it.id } }
        require(ids.size == ids.toSet().size) { "Families share a model group id: $ids" }
    }

    private fun ofFile(fileName: String): GameRules {
        val disk = disks.of(fileName)
        return (families.firstOrNull { disk != null && it.slots.bootSlotFor(disk) != null } ?: families.first()).rules
    }

    private fun ofGroup(group: ModelGroup): GameRules =
        families.firstOrNull { group in it.groups }?.rules ?: error("No family has the group ${group.id}")

    override val catalogAssets: List<String> = families.flatMap { it.rules.catalogAssets }

    override val naming: DiskNaming = Naming()

    override fun forDisks(disks: DiskNames): GameRules = CombinedGameRules(families, disks)

    override fun gamesGroupFor(fileName: String): ModelGroup = ofFile(fileName).gamesGroupFor(fileName)

    override fun groupNamed(machine: String): ModelGroup? = families.firstNotNullOfOrNull { it.rules.groupNamed(machine) }

    override fun group(id: String): ModelGroup? = families.firstNotNullOfOrNull { it.rules.group(id) }

    override fun groupBySize(fileName: String, size: Long): ModelGroup? = ofFile(fileName).groupBySize(fileName, size)

    override fun groupByContents(fileName: String, channel: FileChannel): ModelGroup? =
        ofFile(fileName).groupByContents(fileName, channel)

    override fun romChoices(group: ModelGroup): List<RomChoice> = ofGroup(group).romChoices(group)

    override fun romFile(choice: RomChoice): String {
        val family = families.firstOrNull { family -> family.groups.any { choice in family.rules.romChoices(it) } }
            ?: error("No family has the ROM ${choice.title}")
        return family.rules.romFile(choice)
    }

    override fun startProblem(fileName: String, open: () -> InputStream): String? = ofFile(fileName).startProblem(fileName, open)

    private inner class Naming : DiskNaming {
        private fun of(fileName: String): DiskNaming = ofFile(fileName).naming

        override fun groups(names: List<String>): List<List<Int>> =
            names.indices.groupBy { ofFile(names[it]) }.flatMap { (rules, indices) ->
                rules.naming.groups(indices.map(names::get)).map { group -> group.map(indices::get) }
            }

        override fun displayTitle(fileName: String): String = of(fileName).displayTitle(fileName)

        override fun tags(fileName: String): List<String> = of(fileName).tags(fileName)

        override fun diskLabel(fileName: String, gameFiles: List<String>): String? = of(fileName).diskLabel(fileName, gameFiles)

        override fun orderKey(label: String?, fileName: String): String = of(fileName).orderKey(label, fileName)

        override fun guessBoot(disks: List<Pair<String, String?>>): String? =
            disks.firstOrNull()?.let { (first, _) -> of(first).guessBoot(disks) }

        override fun disksToOffer(current: String, names: List<String>): List<String> {
            val family = ofFile(current)
            return family.naming.disksToOffer(current, names.filter { ofFile(it) === family })
        }
    }
}
