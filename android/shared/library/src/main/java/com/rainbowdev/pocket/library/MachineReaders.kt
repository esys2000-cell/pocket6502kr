package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.ModelGroup

/**
 * Every machine family's [ProgramReaders], each for the games of its model
 * groups. A game's files are only ever read by its own machine's ([of]), so
 * another machine's disk system is never asked about a file, or named to
 * the player (an Atari game's .zip is no Apple disk).
 */
class MachineReaders(private val families: List<Family>) {

    /** One family's [readers], for the games of its [groups]. */
    class Family(val groups: List<ModelGroup>, val readers: ProgramReaders)

    init {
        val ids = families.flatMap { family -> family.groups.map { it.id } }
        require(ids.size == ids.toSet().size) { "Families share a model group: $ids" }
    }

    /** The readers of a game of [group]: its own machine's; none for a group no family has, or a game whose machine is unknown (null). */
    fun of(group: ModelGroup?): ProgramReaders = families.firstOrNull { group in it.groups }?.readers ?: NONE

    /**
     * For a saved START A PROGRAM, whose card's machine isn't known where
     * it's read: a reader of some machine that reads [disk] and starts
     * [type]; null when none does, so the start is dropped.
     */
    fun startingReader(disk: String, type: FileType): ProgramReader? =
        families.firstNotNullOfOrNull { family -> family.readers.forDisk(disk)?.takeIf { it.canStart(type) } }

    private companion object {
        val NONE = ProgramReaders(emptyList())
    }
}
