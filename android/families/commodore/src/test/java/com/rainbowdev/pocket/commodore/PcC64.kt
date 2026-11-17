package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.libretro.PcHost
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assume.assumeTrue
import org.junit.rules.ExternalResource
import org.junit.rules.TemporaryFolder
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.io.File

/**
 * vice-libretro's C64 (x64sc, built for the PC by buildPcCore) in pcTest's
 * JVM, as a test's rule: the one game its test class may have
 * ([PcHostTest]), its text screen and clock read from RAM, closed after the
 * test. [ViceOnPc] loads a game straight into the engine process; [C64OnPc]
 * starts one as the app does. Without the core (tools/fetch-engines.sh) or
 * the ROMs (roms/c64, never in the repository), the test is skipped, saying so.
 */
abstract class PcC64 : ExternalResource() {
    private val folders = TemporaryFolder()
    /** The test's own folder, for its media. */
    val folder: File get() = folders.root
    protected val core = File(System.getProperty(CORE_PROPERTY).orEmpty())
    protected val roms = File(System.getProperty(ROMS_PROPERTY).orEmpty())

    override fun apply(base: Statement, description: Description): Statement =
        folders.apply(super.apply(base, description), description)

    override fun before() {
        assumeTrue("no PC build of vice-libretro at $core (tools/fetch-engines.sh)", core.isFile)
        for (rom in C64Roms.catalog.specs) assumeTrue("no ${rom.canonicalName} in $roms", roms.resolve(rom.canonicalName).isFile)
    }

    /** [bytes] as the file [name] in the test's folder. */
    fun write(name: String, bytes: ByteArray): File = File(folder, name).apply { writeBytes(bytes) }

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

    /** Waits until a row of the screen is [text] and nothing else. */
    fun awaitLine(text: String, timeoutMs: Long = 60_000) {
        try {
            eventually(timeoutMs) { screen().lines().firstOrNull { it.trimEnd() == text } }
        } catch (late: IllegalStateException) {
            throw AssertionError("no line \"$text\" on screen within $timeoutMs ms:\n${screen()}", late)
        }
    }

    /** Waits until rows of the screen, one after another, are [rows] and nothing else. */
    fun awaitRows(vararg rows: String, timeoutMs: Long = 60_000) {
        try {
            eventually(timeoutMs) {
                screen().lines().map { it.trimEnd() }.windowed(rows.size).firstOrNull { it == rows.toList() }
            }
        } catch (late: IllegalStateException) {
            throw AssertionError("no rows ${rows.toList()} on screen within $timeoutMs ms:\n${screen()}", late)
        }
    }

    /** Waits [seconds] of the C64's own time, by its jiffy clock (a sixtieth of a second a tick). */
    fun awaitC64Time(seconds: Double) {
        val until = jiffies() + (seconds * 60).toLong()
        eventually { jiffies().takeIf { it >= until } }
    }

    /** The clock BASIC's TI shows: $A0 to $A2, highest byte first. A reset sets it back to 0. */
    fun jiffies(): Long {
        val ram = ram()
        return (0xA0..0xA2).fold(0L) { clock, at -> (clock shl 8) or (ram[at].toLong() and 0xFF) }
    }

    /** The byte at [address] in the C64's RAM. */
    fun peek(address: Int): Int = ram()[address].toInt() and 0xFF

    private fun ram(): ByteArray = checkNotNull(PcHost.systemRam()) { "vice-libretro shows the C64's RAM" }

    companion object {
        /** Set by the family's build file for pcTest. */
        const val CORE_PROPERTY = "pocket.vice.core"
        const val ROMS_PROPERTY = "pocket.c64.roms"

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
