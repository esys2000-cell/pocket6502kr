package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.libretro.EngineProcess
import com.rainbowdev.pocket.libretro.GameLoad
import com.rainbowdev.pocket.libretro.LibretroGame
import com.rainbowdev.pocket.libretro.LoadResult
import com.rainbowdev.pocket.libretro.PcHost
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.PcProcessLauncher
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.rules.ExternalResource
import org.junit.rules.TemporaryFolder
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.io.File

/**
 * vice-libretro's C64 (x64sc, built for the PC by buildPcCore) in pcTest's
 * JVM, as a test's rule: the one game its test class may have
 * ([PcHostTest]), run as fast as the PC goes, its text screen read from
 * RAM, closed after the test. Without the core (tools/fetch-engines.sh) or
 * the ROMs (roms/c64, never in the repository), the test is skipped, saying so.
 */
class ViceOnPc : ExternalResource() {
    private val folders = TemporaryFolder()
    /** The test's own folder, for its media. */
    val folder: File get() = folders.root
    private val core = File(System.getProperty(CORE_PROPERTY).orEmpty())
    private val roms = File(System.getProperty(ROMS_PROPERTY).orEmpty())
    private var launched: EngineProcess? = null
    val process: EngineProcess get() = checkNotNull(launched) { "the rule launches the game's process before the test" }

    override fun apply(base: Statement, description: Description): Statement =
        folders.apply(super.apply(base, description), description)

    override fun before() {
        assumeTrue("no PC build of vice-libretro at $core (tools/fetch-engines.sh)", core.isFile)
        for (rom in ROMS) assumeTrue("no $rom in $roms", roms.resolve(rom).isFile)
        launched = PcProcessLauncher().launch {}
    }

    override fun after() {
        launched?.close()
    }

    /** [bytes] as the file [name] in the test's folder. */
    fun write(name: String, bytes: ByteArray): File = File(folder, name).apply { writeBytes(bytes) }

    /** Loads [content] with the core's [options], and runs it as fast as the PC goes. */
    fun start(content: File, options: Map<String, String> = emptyMap()) {
        val system = systemFolder()
        val saves = File(folder, "saves").apply { mkdirs() }
        val game = LibretroGame(content.path, options, system.path, null)
        assertEquals(LoadResult.Loaded, process.load(GameLoad(core.path, game, saves.path, C64Keyboard.typing)))
        process.setSpeedPercent(AS_FAST_AS_IT_GOES)
        process.run()
    }

    /** The ROMs where vice-libretro looks for them: system/vice/C64 and system/vice/DRIVES. */
    private fun systemFolder(): File {
        val system = File(folder, "system")
        for (rom in ROMS) {
            val place = if (rom.startsWith("dos1541")) "vice/DRIVES" else "vice/C64"
            roms.resolve(rom).copyTo(system.resolve("$place/$rom"))
        }
        return system
    }

    /** The text screen: 25 rows of 40, a newline after each. */
    fun screen(): String {
        val ram = ram()
        return (0 until ROWS).joinToString("") { row ->
            (0 until COLUMNS).map { col -> ascii(ram[SCREEN + row * COLUMNS + col]) }.joinToString("") + "\n"
        }
    }

    /** Waits until the screen shows [text]; fails after [timeoutMs] of the PC's time, showing the screen. */
    fun awaitScreen(text: String, timeoutMs: Long = 60_000) {
        try {
            eventually(timeoutMs) { screen().takeIf { text in it } }
        } catch (late: IllegalStateException) {
            throw AssertionError("\"$text\" not on screen within $timeoutMs ms:\n${screen()}", late)
        }
    }

    /** Waits [seconds] of the C64's own time, by its jiffy clock (a sixtieth of a second a tick). */
    fun awaitC64Time(seconds: Double) {
        val until = jiffies() + (seconds * 60).toLong()
        eventually { jiffies().takeIf { it >= until } }
    }

    /** Presses and lets go of the key [retrok], held a few of the C64's keyboard scans. */
    fun press(retrok: Int) {
        process.key(retrok, true)
        awaitC64Time(0.1)
        process.key(retrok, false)
    }

    /** The clock BASIC's TI shows: $A0 to $A2, highest byte first. */
    private fun jiffies(): Long {
        val ram = ram()
        return (0xA0..0xA2).fold(0L) { clock, at -> (clock shl 8) or (ram[at].toLong() and 0xFF) }
    }

    private fun ram(): ByteArray = checkNotNull(PcHost.systemRam()) { "vice-libretro shows the C64's RAM" }

    companion object {
        /** Set by the family's build file for pcTest. */
        const val CORE_PROPERTY = "pocket.vice.core"
        const val ROMS_PROPERTY = "pocket.c64.roms"

        const val RETROK_RETURN = 13
        /** RetroPad 0, which vice-libretro gives the C64's joystick port 2 by default. */
        const val STICK = 0
        const val JOYPAD_B = 0
        const val JOYPAD_UP = 4
        const val JOYPAD_DOWN = 5
        const val JOYPAD_LEFT = 6
        const val JOYPAD_RIGHT = 7

        private val ROMS = listOf(
            "basic-901226-01.bin", "kernal-901227-03.bin", "chargen-901225-01.bin",
            "dos1541-325302-01+901229-05.bin", "dos1541ii-251968-03.bin"
        )
        /** The emulator thread runs frames back to back. */
        private const val AS_FAST_AS_IT_GOES = 100_000
        private const val SCREEN = 0x0400
        private const val COLUMNS = 40
        private const val ROWS = 25

        /**
         * A screen code as ASCII: letters, digits and punctuation as they are, £ ↑ ← as the
         * keyboard's `\` `^` `_` ([C64Keyboard]), graphics as '#'; reversed as plain.
         */
        private fun ascii(code: Byte): Char {
            val c = code.toInt() and 0x7F
            return when {
                c == 0 -> '@'
                c <= 26 -> 'A' + c - 1
                c < 32 -> "[\\]^_"[c - 27]
                c < 64 -> c.toChar()
                else -> '#'
            }
        }
    }
}
