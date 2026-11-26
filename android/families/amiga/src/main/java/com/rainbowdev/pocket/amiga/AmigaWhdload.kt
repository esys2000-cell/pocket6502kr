package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.media.LhaArchive
import com.rainbowdev.pocket.media.LhaEntry
import com.rainbowdev.pocket.roms.RomRecogniser
import com.rainbowdev.pocket.roms.RomRecognition
import java.io.File
import java.io.IOException

/**
 * A WHDLoad game's start (WHDLOAD_DESIGN.md): PUAE mounts the game's
 * archive read-only as DH0 and boots the folder `WHDLoad` in its save
 * folder, which this builds, with no AmigaOS file in it (WH-e):
 *
 * - `C/WHDLoad`, from the player's WHDLoad package ([AmigaRoms.WHDLOAD]);
 * - `Devs/Kickstarts`: the player's Kickstart 1.3 and 3.1 as WHDLoad names
 *   them, each with its relocation table from Aminet's package
 *   ([AmigaRoms.KICKSTART_TABLES]), for the games whose slave boots one;
 * - `S/Startup-Sequence`, ours: into the slave's folder, then WHDLoad with
 *   the slave, its saves in `WHDSaves:` (PUAE's volume beside it), not in
 *   the read-only archive.
 *
 * WHDLoad's own preferences go in the core's system folder, where PUAE
 * takes them from into the folder.
 */
internal class AmigaWhdload(
    /** The app's ROM files: the Kickstarts and the two packages, under their canonical names. */
    private val roms: File
) {
    /**
     * Builds the folders for [game] (a WHDLoad archive), its [slave] the one
     * chosen to start (null: its main one, [AmigaWhdloadGame.main]).
     */
    fun prepare(game: File, slave: String?, folders: Folders): Prepared {
        val packages = listOf(AmigaRoms.WHDLOAD, AmigaRoms.KICKSTART_TABLES).map { File(roms, it.canonicalName) }
        if (packages.any { !it.isFile }) return Prepared.CantStart(NEEDS_PACKAGES)
        val chosen = try {
            AmigaWhdloadGame(LhaArchive(game)).let { if (slave == null) it.main() else it.slave(slave) }
        } catch (e: IOException) {
            return Prepared.CantStart("This WHDLoad game can't be read: ${e.message}")
        } ?: return Prepared.CantStart(if (slave == null) SEVERAL_SLAVES else "This game has no slave $slave.")
        val helper = File(folders.saves, HELPER).apply { deleteRecursively(); mkdirs() }
        val (whdload, tables) = packages.map(::LhaArchive)
        write(File(helper, "C/WHDLoad"), whdload.read(whdload.find(WHDLOAD_PROGRAM)!!, MAX_PROGRAM_BYTES))
        whdload.find(WHDLOAD_PREFS)?.let { write(File(folders.system, "WHDLoad.prefs"), whdload.read(it, MAX_PROGRAM_BYTES)) }
        for (core in AmigaCoreModel.entries) {
            val image = kickstartImage(core) ?: continue
            write(File(helper, "Devs/Kickstarts/${core.kickstart}"), image)
            write(File(helper, "Devs/Kickstarts/${core.kickstart}.RTB"), tables.read(tables.find(table(core))!!, MAX_PROGRAM_BYTES))
        }
        write(File(helper, "S/Startup-Sequence"), startupSequence(chosen).toByteArray(Charsets.ISO_8859_1))
        return Prepared.Ready(chosen.path)
    }

    /**
     * [core]'s Kickstart as WHDLoad loads it, the chip's own bytes; null
     * without the player's. ROM SETUP took the file as one of the
     * Kickstart's images, so one twice the chip's size is the chip stored
     * twice over (Kickstart 1.3's 512 KB copies): its first half.
     */
    private fun kickstartImage(core: AmigaCoreModel): ByteArray? {
        val rom = File(roms, AmigaRoms.kickstart(core).canonicalName).takeIf { it.isFile } ?: return null
        return rom.readBytes().copyOf(core.kickstartBytes)
    }

    /** The folders a start writes in: the core's [saves], where PUAE looks for WHDLoad's, and its [system]. */
    data class Folders(val saves: File, val system: File)

    /** What [prepare] made of a WHDLoad game. */
    sealed interface Prepared {
        /** The folders are built to start the slave at [slave] in the archive. */
        data class Ready(val slave: String) : Prepared

        /** It can't start, and [problem] says why, in the player's words. */
        data class CantStart(val problem: String) : Prepared
    }

    companion object {
        /** PUAE's name for its WHDLoad folder, in its save folder. */
        const val HELPER = "WHDLoad"
        private const val WHDLOAD_PROGRAM = "WHDLoad/C/WHDLoad"
        private const val WHDLOAD_PREFS = "WHDLoad/S/WHDLoad.prefs"
        /** WHDLoad has needed no key file since 18.2. */
        private const val OLDEST_MAJOR = 18
        private const val OLDEST_MINOR = 2
        private const val MAX_PROGRAM_BYTES = 4L * 1024 * 1024
        private val VERSION = Regex("""\${'$'}VER: WHDLoad (\d+)\.(\d+)""")

        const val NEEDS_PACKAGES = "WHDLoad games need WHDLoad and its Kickstart tables. Add them in SYS → ROMS."
        /**
         * A start of an archive with no main slave that wasn't told which: one
         * not from the game's page, whose BOOT asks (RESET with it in HD). True
         * whether or not the card's programs are set up yet.
         */
        const val SEVERAL_SLAVES = "This game has more than one program in it, so BOOT can't choose. Start one with " +
            "START A PROGRAM. If that button isn't there, add the programs in PROGRAMS first."

        /** Our boot script: into the slave's folder on DH0, then WHDLoad, preloaded, its saves in WHDSaves:. */
        fun startupSequence(slave: LhaEntry): String {
            val folder = slave.path.substringBeforeLast('/', "")
            return "CD \"DH0:$folder\"\nWHDLoad:C/WHDLoad \"${slave.name}\" PRELOAD SAVEPATH=WHDSaves:\n"
        }

        /** The relocation table for [core]'s Kickstart in Aminet's package. */
        fun table(core: AmigaCoreModel) = "Kickstarts/${core.kickstart}.RTB"

        /** WHDLoad's user package from whdload.de: its program, 18.2 or later. */
        val WHDLOAD_PACKAGE = RomRecogniser { file ->
            inArchive(file) { lha ->
                val program = lha.find(WHDLOAD_PROGRAM) ?: return@inArchive RomRecognition.Not("NOT WHDLOAD'S PACKAGE")
                val found = VERSION.find(String(lha.read(program, MAX_PROGRAM_BYTES), Charsets.ISO_8859_1))
                    ?: return@inArchive RomRecognition.Not("WHDLOAD OF NO KNOWN VERSION")
                val (major, minor) = found.destructured.let { (a, b) -> a.toInt() to b.toInt() }
                val name = "WHDLOAD $major.$minor"
                val recentEnough = major > OLDEST_MAJOR || (major == OLDEST_MAJOR && minor >= OLDEST_MINOR)
                if (recentEnough) RomRecognition.Is(name) else RomRecognition.Not("$name: $OLDEST_MAJOR.$OLDEST_MINOR OR LATER NEEDED")
            }
        }

        /** Aminet's SKick package: the relocation tables for Kickstart 1.3 and 3.1. */
        val KICKSTART_TABLE_PACKAGE = RomRecogniser { file ->
            inArchive(file) { lha ->
                val missing = AmigaCoreModel.entries.map(::table).filter { lha.find(it) == null }
                if (missing.isEmpty()) RomRecognition.Is("KICKSTART TABLES") else RomRecognition.Not("NO ${missing.first().substringAfter('/')}")
            }
        }

        private fun inArchive(file: File, recognise: (LhaArchive) -> RomRecognition): RomRecognition = try {
            recognise(LhaArchive(file))
        } catch (e: IOException) {
            RomRecognition.Not("NOT AN LHA ARCHIVE")
        }

        private fun write(file: File, bytes: ByteArray) {
            file.parentFile?.mkdirs()
            file.writeBytes(bytes)
        }
    }
}

/**
 * The slaves in a WHDLoad game's archive: each a `.slave`, the program
 * WHDLoad runs it with. The [main] one is BOOT's; any others are started
 * by name (START A PROGRAM).
 */
internal class AmigaWhdloadGame(lha: LhaArchive) {
    val slaves: List<LhaEntry> = lha.entries.filter { !it.isFolder && it.name.endsWith(".slave", ignoreCase = true) }

    /** The main slave ([main] of their paths). */
    fun main(): LhaEntry? = main(slaves.map { it.path })?.let(::slave)

    /** The slave at [path] in the archive. */
    fun slave(path: String): LhaEntry? = slaves.firstOrNull { it.path.equals(path, ignoreCase = true) }

    companion object {
        /** Of the slaves at [paths], the only one, or the one named as its folder (`Game/Game.slave`); null when neither is so. */
        fun main(paths: List<String>): String? = paths.singleOrNull()
            ?: paths.singleOrNull { it.substringAfterLast('/').substringBeforeLast('.').equals(it.substringBeforeLast('/', "").substringAfterLast('/'), ignoreCase = true) }
    }
}
