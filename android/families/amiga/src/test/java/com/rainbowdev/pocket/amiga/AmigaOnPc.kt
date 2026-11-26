package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.engineStart
import com.rainbowdev.pocket.libretro.CoreFolders
import com.rainbowdev.pocket.libretro.EngineProcess
import com.rainbowdev.pocket.libretro.FrameCrop
import com.rainbowdev.pocket.libretro.GameLoad
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.LibretroGame
import com.rainbowdev.pocket.libretro.LoadResult
import com.rainbowdev.pocket.libretro.PcHost
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.PcProcessLauncher
import com.rainbowdev.pocket.libretro.TypingTable
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.rules.ExternalResource
import org.junit.rules.TemporaryFolder
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.io.File

/**
 * PUAE's core (built for the PC by buildPcCore) in pcTest's JVM, as a
 * test's rule: a game of the test's own, the one its test class may have
 * ([PcHostTest]), with the family's own options for its model ([AmigaMachine.options]),
 * paced by the host as the family's is. The Amiga's memory is read at its own addresses
 * through the core's memory map. Without the core (tools/fetch-engines.sh)
 * the test is skipped, saying so; [kickstart] and [disk] skip it without
 * the user's own ROMs and disks (roms/amiga, disks/amiga).
 */
class AmigaOnPc : ExternalResource() {
    private val folders = TemporaryFolder()
    private val core = File(System.getProperty(CORE_PROPERTY).orEmpty())
    private var launched: EngineProcess? = null
    private var started: AmigaModel? = null
    val process: EngineProcess get() = checkNotNull(launched) { "start the game before using its process" }
    private val system: File get() = File(folders.root, "system").apply { mkdirs() }

    override fun apply(base: Statement, description: Description): Statement =
        folders.apply(super.apply(base, description), description)

    override fun before() {
        assumeTrue("no PC build of PUAE's core at $core (tools/fetch-engines.sh)", core.isFile)
    }

    override fun after() {
        launched?.close()
    }

    /** The user's Kickstart [name] (roms/amiga), put in the system folder as [model]'s; skips the test without it. */
    fun kickstart(name: String, model: AmigaModel) {
        val rom = File(System.getProperty(ROMS_PROPERTY).orEmpty(), name)
        assumeTrue("no Kickstart $rom (the user's own; roms/amiga)", rom.isFile)
        rom.copyTo(File(system, model.core.kickstart))
    }

    /** The user's ROM folder's file [name] (roms/amiga); skips the test without it. */
    fun rom(name: String): File =
        File(System.getProperty(ROMS_PROPERTY).orEmpty(), name).also { assumeTrue("no $it (the user's own; roms/amiga)", it.isFile) }

    /** A disk of the test's own, [bytes] in a file named [name]: its working copy, as the app's. */
    fun disk(name: String, bytes: ByteArray): File = File(folders.root, name).apply { writeBytes(bytes) }

    /** The core's saves folder. */
    val saves: File get() = File(folders.root, "saves").apply { mkdirs() }

    /** The user's disk [name] (disks/amiga); skips the test without it. */
    fun disk(name: String): File =
        File(System.getProperty(DISKS_PROPERTY).orEmpty(), name).also { assumeTrue("no disk $it (disks/amiga)", it.isFile) }

    /** Starts [model] with [content] in DF0:, on the family's options, FAST LOADING as [fastLoading] says. */
    fun start(model: AmigaModel, content: File, fastLoading: Boolean = false) {
        val machine = AmigaMachine()
        val options = machine.options(model) + machine.fastLoading.options(fastLoading)
        val game = LibretroGame(content.path, options, system.path, null)
        started = model
        val process = PcProcessLauncher().launch {}.also { launched = it }
        val load = GameLoad(core.path, game, saves.path, TypingTable.of(emptyMap()))
        assertEquals(LoadResult.Loaded, process.load(load))
        process.run()
    }

    /**
     * Starts [model] as the app does, through [AmigaMachine.game], with
     * [media] in its drives and the player's ROM folder (roms/amiga, its files
     * under their canonical names) as the app's ROM files; what the start
     * made of them ([GamePlan.CantStart]: nothing runs).
     */
    fun startAsTheApp(model: AmigaModel, media: Map<SlotId, File>): GamePlan {
        val roms = File(System.getProperty(ROMS_PROPERTY).orEmpty())
        val machine = AmigaMachine()
        val start = engineStart(model = model, media = media.mapValues { it.value.path }, romDirectory = roms.path)
        val plan = machine.game(start, CoreFolders(game = folders.newFolder(), saves = saves))
        if (plan !is GamePlan.Ready) return plan
        started = model
        val process = PcProcessLauncher().launch {}.also { launched = it }
        assertEquals(LoadResult.Loaded, process.load(GameLoad(core.path, plan.game, saves.path, TypingTable.of(emptyMap()))))
        process.run()
        return plan
    }

    /** The picture now, the core's whole frame: width, height, then each pixel's RGB; null before one. */
    fun frame(): IntArray? = process.snapshotFrame(FrameCrop.NONE)

    /** The Amiga's big-endian long at [address]; null where no RAM is. */
    fun long(address: Long): Long? =
        read(address, 4)?.fold(0L) { value, byte -> (value shl 8) or (byte.toLong() and 0xFF) }

    /** A big-endian word at [address], as [long]. */
    fun word(address: Long): Int? = read(address, 2)?.let { (it[0].toInt() and 0xFF shl 8) or (it[1].toInt() and 0xFF) }

    /**
     * [size] bytes at the Amiga's [address], from the RAM bank holding it:
     * PUAE's memory map names CHIP, SLOW and FAST, each from its own 0, so
     * an address is taken off where its bank sits on the Amiga.
     */
    private fun read(address: Long, size: Int): ByteArray? = RAM_BANKS.entries
        .filter { (_, start) -> address >= start }
        .maxByOrNull { (_, start) -> start }
        ?.let { (bank, start) -> process.readMemory(bank, address - start, size) }

    /**
     * exec.library's version, once Kickstart has set it up: its base is the
     * long at address 4, and a library's version is the word 20 bytes in.
     */
    fun execVersion(): Int = eventually(timeoutMs = 20_000) {
        long(EXEC_BASE_POINTER)?.takeIf { it != 0L }?.let { base -> word(base + LIB_VERSION)?.takeIf { it != 0 } }
    }

    /** The started model's own frames a second: its TV's. */
    val fps: Int
        get() = when (checkNotNull(started) { "start the game first" }.tv) {
            AmigaTv.PAL -> 50
            AmigaTv.NTSC -> 60
        }

    /** The frames the core runs in [ms] of the PC's time. */
    fun framesIn(ms: Long): Long {
        val first = PcHost.framesRun()
        Thread.sleep(ms)
        return PcHost.framesRun() - first
    }

    companion object {
        private const val CORE_PROPERTY = "pocket.puae.core"
        private const val ROMS_PROPERTY = "pocket.amiga.roms"
        private const val DISKS_PROPERTY = "pocket.amiga.disks"
        /** Each RAM bank and where it sits on the Amiga: CHIP from 0, FAST (Zorro II) from $200000, SLOW from $C00000. */
        private val RAM_BANKS = mapOf("CHIP" to 0L, "FAST" to 0x200000L, "SLOW" to 0xC00000L)
        private const val EXEC_BASE_POINTER = 4L
        private const val LIB_VERSION = 20L
    }
}
