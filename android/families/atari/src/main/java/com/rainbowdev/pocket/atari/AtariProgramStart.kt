package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.SectorRead

/**
 * How START A PROGRAM starts a machine-code file on a DOS 2 disk: the one rule the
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

    companion object {
        /**
         * [entry] of [disk], whose DOS is [dos] (null: none to start
         * through), as START A PROGRAM starts it; null when it can't.
         */
        fun of(disk: AtariDiskImage, dos: AtariDosStart?, entry: AtariDos.Entry): AtariProgramStart? {
            val bytes = AtariDos.read(disk, entry)?.takeIf(AtariDos::isProgram) ?: return null
            return dos?.let { ThroughDos(it, entry.name) } ?: WithoutDos(bytes)
        }
    }
}
