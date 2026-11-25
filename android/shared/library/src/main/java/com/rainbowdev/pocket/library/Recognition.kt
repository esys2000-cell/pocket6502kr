package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.DiskNames
import com.rainbowdev.pocket.core.ModelGroup

/*
 * Which machine a file is for (MEDIA_RECOGNITION_DESIGN.md): the words the
 * families and the library share. A file several machines' drives take is
 * recognised by each family it could be for ([GameRules.recognize]), and
 * [FileMachines] weighs their claims.
 */

/** How a family knows a file is one of its machines'. Ordered: a later one is surer. */
enum class Certainty {
    /** Only that its drive takes the file's extension. */
    BY_EXTENSION,

    /** Its size or its structure fits (a 140 KB disk, a program's load address). */
    BY_SHAPE,

    /** A mark only that machine's files carry (a header's magic words). */
    BY_SIGNATURE
}

/** A family's word that a file is [group]'s, [certainty] sure. */
data class Claim(val group: ModelGroup, val certainty: Certainty)

/**
 * A file of the folder as a family recognises it: its [name], the [disk] it
 * holds (the same, but for a packed file: the disk inside), the disk's
 * [size] when known without reading (-1: a packed file's, or a listing that
 * didn't say), and its bytes. The file is opened only when [read] is first
 * called, so a family that knows from the name and size alone costs nothing.
 */
interface MediaFile {
    val name: String
    val disk: String
    val size: Long

    /**
     * [length] bytes of the disk from [offset] (a packed file's, unpacked);
     * null when the disk is shorter, or can't be read.
     */
    fun read(offset: Long, length: Int): ByteArray?
}

/** What a file is for, as the library knows it now. */
sealed interface FileMachine {
    /** The machines whose drives start it, in the app's family order: MACHINE's choices. */
    val candidates: List<ModelGroup>

    /** [group]'s, [certainty] sure; [BY_EXTENSION][Certainty.BY_EXTENSION] when only one machine takes it. */
    data class Known(val group: ModelGroup, val certainty: Certainty, override val candidates: List<ModelGroup>) : FileMachine

    /**
     * Several machines' drives take it and nothing told them apart (MR-c):
     * [tied] are the machines its surest claims were as sure of (all of
     * [candidates] when none claimed it), which BOOT's question offers.
     * [likely], one of them, is the one most of the folder's other files
     * are for, if any is: BOOT's question offers it first.
     */
    data class Unknown(
        override val candidates: List<ModelGroup>,
        val tied: List<ModelGroup>,
        val likely: ModelGroup?
    ) : FileMachine

    /**
     * Several machines' drives take it and it hasn't been looked at yet (a
     * folder listed by an older version, until its files are): taken as
     * [assumed], the first family's, as before anything looked.
     */
    data class NotLooked(val assumed: ModelGroup, override val candidates: List<ModelGroup>) : FileMachine
}

/**
 * What the library knows of a folder's files: the disk each holds
 * ([disks]: a zip's, as the listing read it) and the machine each is for
 * ([machines], by file name, as [FileMachines.machines] weighed them).
 */
class FolderFiles(val disks: DiskNames, val machines: Map<String, FileMachine>) {
    companion object {
        /** Nothing read: files are known by their names alone. */
        val BY_NAME = FolderFiles(DiskNames.BY_NAME, emptyMap())
    }
}
