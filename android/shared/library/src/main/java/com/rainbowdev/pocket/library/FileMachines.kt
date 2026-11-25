package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.ModelGroup

/**
 * Which machine each of a folder's files is for (MEDIA_RECOGNITION_DESIGN.md
 * section 5). A file's candidates are the model groups with a drive that
 * starts it; with one, that's its machine and nothing is read. With several,
 * the families it could be for recognise it ([GameRules.recognize]); the
 * surest claim wins, and a tie is [FileMachine.Unknown]: the app doesn't
 * guess (MR-c).
 */
class FileMachines(val families: List<Family>) {

    /** One family: its rules, which recognise its files, and its models, whose drives say which files could be its. */
    class Family(val rules: GameRules, val models: ModelCatalog)

    init {
        require(families.isNotEmpty()) { "No families" }
    }

    /**
     * The groups that could start [disk] (a disk's name, not a zip's), in the
     * app's family order: those with a booting drive that takes it, else
     * (a disk only a second drive takes) those with any drive that does.
     */
    fun candidates(disk: String): List<ModelGroup> =
        groupsTaking(disk) { slots -> slots.any { it.boots && it.takes(disk) } }
            .ifEmpty { groupsTaking(disk) { slots -> slots.any { it.takes(disk) } } }

    private fun groupsTaking(disk: String, takes: (List<MediaSlot>) -> Boolean): List<ModelGroup> =
        families.flatMap { family ->
            family.models.groups.filter { group -> family.models.modelsOf(group).any { takes(it.slots) } }
        }

    /** True when [disk] could be more than one machine's, so its file is recognised. */
    fun needsLook(disk: String): Boolean = candidates(disk).size > 1

    /**
     * The claims of the families [file] could be for, on its candidates
     * only: each group's surest. A family that doesn't claim it says it
     * isn't its own.
     */
    fun recognize(file: MediaFile): List<Claim> {
        val candidates = candidates(file.disk)
        return families.filter { family -> family.models.groups.any { it in candidates } }
            .flatMap { it.rules.recognize(file) }
            .filter { it.group in candidates }
            .groupBy { it.group }
            .map { (_, claims) -> claims.maxBy { it.certainty } }
    }

    /**
     * The claims [name]'s disk ([disk], [size] bytes, -1 unknown) gets from
     * its name and size alone, worked out again whenever they're needed;
     * null when a family needs its bytes, so it's opened and the answer
     * kept ([recognize]).
     */
    fun recognizeUnread(name: String, disk: String, size: Long): List<Claim>? {
        val unread = UnreadFile(name, disk, size)
        val claims = recognize(unread)
        return claims.takeUnless { unread.asked }
    }

    /** A file not opened: a family that reads it gets nothing, and it's noted. */
    private class UnreadFile(override val name: String, override val disk: String, override val size: Long) : MediaFile {
        var asked = false
            private set

        override fun read(offset: Long, length: Int): ByteArray? {
            asked = true
            return null
        }
    }

    /** A folder's file as [machines] weighs it: [disk] null for a zip not read; [claims] null when not looked at. */
    data class Looked(val name: String, val disk: String?, val claims: List<Claim>?)

    /**
     * Each of [files]' machine, by its name. An [FileMachine.Unknown]'s
     * likely one is the candidate most of the others are [FileMachine.Known]
     * to be for (none on a tie).
     */
    fun machines(files: List<Looked>): Map<String, FileMachine> {
        val weighed = files.associate { it.name to weigh(it) }
        val counts = weighed.values.filterIsInstance<FileMachine.Known>().groupingBy { it.group }.eachCount()
        return weighed.mapValues { (_, machine) ->
            if (machine is FileMachine.Unknown) machine.copy(likely = mostOf(machine.tied, counts)) else machine
        }
    }

    private fun weigh(file: Looked): FileMachine {
        val disk = file.disk ?: return FileMachine.NotLooked(assumed(file.name), emptyList())
        val candidates = candidates(disk)
        candidates.singleOrNull()?.let { return FileMachine.Known(it, Certainty.BY_EXTENSION, candidates) }
        val claims = file.claims
        if (claims == null || candidates.isEmpty()) return FileMachine.NotLooked(assumed(disk), candidates)
        val surest = claims.maxOfOrNull { it.certainty } ?: return FileMachine.Unknown(candidates, tied = candidates, likely = null)
        val top = claims.filter { it.certainty == surest }.map { it.group }
        return top.singleOrNull()?.let { FileMachine.Known(it, surest, candidates) }
            ?: FileMachine.Unknown(candidates, tied = candidates.filter { it in top }, likely = null)
    }

    /** What a file nothing has looked at is taken as: its first family's games' group, as before files were recognised. */
    private fun assumed(disk: String): ModelGroup {
        val first = candidates(disk).firstOrNull()
        val family = families.firstOrNull { first != null && first in it.models.groups } ?: families.first()
        return family.rules.gamesGroupFor(disk)
    }

    private fun mostOf(candidates: List<ModelGroup>, counts: Map<ModelGroup, Int>): ModelGroup? {
        val most = candidates.maxOfOrNull { counts[it] ?: 0 }?.takeIf { it > 0 } ?: return null
        return candidates.filter { (counts[it] ?: 0) == most }.singleOrNull()
    }
}
