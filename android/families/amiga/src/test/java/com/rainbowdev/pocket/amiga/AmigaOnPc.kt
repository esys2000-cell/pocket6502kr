package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.libretro.EngineProcess
import com.rainbowdev.pocket.libretro.FramePacing
import com.rainbowdev.pocket.libretro.GameLoad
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
 * Amiberry's core (built for the PC by buildPcCore) in pcTest's JVM, as a
 * test's rule: a game of the test's own, the one its test class may have
 * ([PcHostTest]), paced by the core as the family's will be
 * ([FramePacing.CORE]). The Amiga's memory is read at its own addresses
 * through the core's memory map. Without the core (tools/fetch-engines.sh)
 * the test is skipped, saying so; [kickstart] and [disk] skip it without
 * the user's own ROMs and disks (roms/amiga, disks/amiga).
 */
class AmigaOnPc : ExternalResource() {
    private val folders = TemporaryFolder()
    private val core = File(System.getProperty(CORE_PROPERTY).orEmpty())
    private var launched: EngineProcess? = null
    val process: EngineProcess get() = checkNotNull(launched) { "start the game before using its process" }
    private val system: File get() = File(folders.root, "system").apply { mkdirs() }

    override fun apply(base: Statement, description: Description): Statement =
        folders.apply(super.apply(base, description), description)

    override fun before() {
        assumeTrue("no PC build of Amiberry's core at $core (tools/fetch-engines.sh)", core.isFile)
    }

    override fun after() {
        launched?.close()
    }

    /** The user's Kickstart [name] (roms/amiga), put in the system folder under [as]; skips the test without it. */
    fun kickstart(name: String, `as`: String) {
        val rom = File(System.getProperty(ROMS_PROPERTY).orEmpty(), name)
        assumeTrue("no Kickstart $rom (the user's own; roms/amiga)", rom.isFile)
        rom.copyTo(File(system, `as`))
    }

    /** The user's disk [name] (disks/amiga); skips the test without it. */
    fun disk(name: String): File =
        File(System.getProperty(DISKS_PROPERTY).orEmpty(), name).also { assumeTrue("no disk $it (disks/amiga)", it.isFile) }

    /**
     * Starts [model] (the core's amiberry_model) with [content] in DF0:,
     * the core keeping time; [loadingLights] as the family's (its drive
     * light, [DRIVE_LIGHT]) for FAST LOADING.
     */
    fun start(model: String, content: File, options: Map<String, String> = emptyMap(), loadingLights: Set<Int> = emptySet()) {
        val saves = File(folders.root, "saves").apply { mkdirs() }
        val game = LibretroGame(content.path, mapOf("amiberry_model" to model) + options, system.path, null)
        val process = PcProcessLauncher().launch {}.also { launched = it }
        val load = GameLoad(core.path, game, saves.path, TypingTable.of(emptyMap()), loadingLights, FramePacing.CORE)
        assertEquals(LoadResult.Loaded, process.load(load))
        process.run()
    }

    /**
     * The Amiga's big-endian long at [address], from whichever of the
     * core's RAM banks (CHIP, SLOW, FAST) holds it; null if none does.
     */
    fun long(address: Long): Long? = RAM_BANKS.firstNotNullOfOrNull { bank ->
        process.readMemory(bank, address, 4)
    }?.fold(0L) { value, byte -> (value shl 8) or (byte.toLong() and 0xFF) }

    /** A big-endian word at [address], as [long]. */
    fun word(address: Long): Int? = RAM_BANKS.firstNotNullOfOrNull { bank ->
        process.readMemory(bank, address, 2)
    }?.let { (it[0].toInt() and 0xFF shl 8) or (it[1].toInt() and 0xFF) }

    /**
     * exec.library's version, once Kickstart has set it up: its base is the
     * long at address 4, and a library's version is the word 20 bytes in.
     */
    fun execVersion(): Int = eventually(timeoutMs = 20_000) {
        long(EXEC_BASE_POINTER)?.takeIf { it != 0L }?.let { base -> word(base + LIB_VERSION)?.takeIf { it != 0 } }
    }

    /** The frames the core runs in [ms] of the PC's time. */
    fun framesIn(ms: Long): Long {
        val first = PcHost.framesRun()
        Thread.sleep(ms)
        return PcHost.framesRun() - first
    }

    /** The core's drive light (libretro's RETRO_LED_DRIVES: on while a drive's motor runs) is on. */
    fun driveLightOn(): Boolean = process.lights() and (1 shl DRIVE_LIGHT) != 0

    companion object {
        /** Amiberry's drive light, LED 1 (RETRO_LED_DRIVES). */
        const val DRIVE_LIGHT = 1
        /** A PAL Amiga's frames a second. */
        const val FPS = 50
        private const val CORE_PROPERTY = "pocket.amiberry.core"
        private const val ROMS_PROPERTY = "pocket.amiga.roms"
        private const val DISKS_PROPERTY = "pocket.amiga.disks"
        private val RAM_BANKS = listOf("CHIP", "SLOW", "FAST")
        private const val EXEC_BASE_POINTER = 4L
        private const val LIB_VERSION = 20L
    }
}
