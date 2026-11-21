package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.libretro.SectorRead

/**
 * How START A PROGRAM starts a file on a DOS 2 disk: the one rule the
 * reader lists files by ([AtariDosPrograms]) and the machine starts them by
 * ([AtariMachine]).
 */
internal sealed interface AtariProgramStart {
    /** Machine code, [file], loaded by the disk's own DOS as it boots: D1 reads [sectors] as given. */
    class ThroughDos(private val dos: AtariDosStart, val file: String) : AtariProgramStart {
        /** Worked out when a start asks, not for every file a listing classes. */
        val sectors: List<SectorRead> get() = dos.loading(file)
    }

    /** Machine code on a disk whose DOS can't be started through: [program], run off the disk without DOS. */
    class WithoutDos(val program: ByteArray) : AtariProgramStart

    /**
     * An Atari BASIC program: the Atari boots with BASIC in and DOS
     * loading nothing (D1 reads [sectors] as given), and at READY `RUN
     * "D:[file]"` is typed.
     */
    data class Basic(val sectors: List<SectorRead>, val file: String) : AtariProgramStart

    companion object {
        /**
         * [entry] of [disk], whose DOS is [dos] (null: none to start
         * through), as START A PROGRAM starts it; null when it can't.
         */
        fun of(disk: AtariDiskImage, dos: AtariDosStart?, entry: AtariDos.Entry): AtariProgramStart? {
            val bytes = AtariDos.read(disk, entry) ?: return null
            return when {
                AtariDos.isProgram(bytes) -> dos?.let { ThroughDos(it, entry.name) } ?: WithoutDos(bytes)
                fileExtension(entry.name) == BASIC_EXTENSION && AtariDos.isBasic(bytes) ->
                    dos?.loadingNothing()?.let { Basic(it, entry.name) }
                else -> null
            }
        }

        /**
         * A SAVEd program's own extension. Turbo-BASIC's (`.TTB`) have the
         * same header but don't run in Atari BASIC; LISTed ones (`.LST`)
         * aren't started yet (SHARED_MODULES_DESIGN.md 15.18).
         */
        private const val BASIC_EXTENSION = "bas"
    }
}
