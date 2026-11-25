package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.media.DiskNaming
import java.io.InputStream

/**
 * Several families' [GameRules] as one, for an app with them all. A file is
 * the family's of the machine it's for ([FileMachines]: the folder's
 * recognition, see [forFolder]; an unknown one's likely machine, else the
 * first it's tied between); a model group or ROM is the family's that has it; a catalog's
 * machine or a kept group id is the first family's that knows it. One
 * family's disks are grouped, labelled and offered only among its own.
 */
class CombinedGameRules(
    private val machines: FileMachines,
    private val folder: FolderFiles = FolderFiles.BY_NAME
) : GameRules {

    private val families = machines.families

    init {
        val ids = families.flatMap { family -> family.models.groups.map { it.id } }
        require(ids.size == ids.toSet().size) { "Families share a model group id: $ids" }
    }

    /** The machine [fileName] is for: the folder's answer, else what its name says. */
    override fun machineOf(fileName: String): FileMachine = folder.machines[fileName]
        ?: machines.machines(listOf(FileMachines.Looked(fileName, folder.disks.of(fileName), claims = null))).getValue(fileName)

    private fun ofFile(fileName: String): GameRules = ofGroup(
        when (val machine = machineOf(fileName)) {
            is FileMachine.Known -> machine.group
            is FileMachine.Unknown -> machine.likely ?: machine.tied.first()
            is FileMachine.NotLooked -> machine.assumed
        }
    )

    private fun ofGroup(group: ModelGroup): GameRules =
        families.firstOrNull { group in it.models.groups }?.rules ?: error("No family has the group ${group.id}")

    override val catalogAssets: List<String> = families.flatMap { it.rules.catalogAssets }

    override val naming: DiskNaming = Naming()

    override fun forFolder(folder: FolderFiles): GameRules = CombinedGameRules(machines, folder)

    override fun gamesGroupFor(fileName: String): ModelGroup = ofFile(fileName).gamesGroupFor(fileName)

    override fun groupNamed(machine: String): ModelGroup? = families.firstNotNullOfOrNull { it.rules.groupNamed(machine) }

    override fun group(id: String): ModelGroup? = families.firstNotNullOfOrNull { it.rules.group(id) }

    /** Each family [file] could be for, asked ([FileMachines.recognize]). */
    override fun recognize(file: MediaFile): List<Claim> = machines.recognize(file)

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
