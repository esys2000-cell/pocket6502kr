package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.ProgramStartOutcome
import com.rainbowdev.pocket.core.ScreenArea
import com.rainbowdev.pocket.core.TextGrid
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.engineStart
import com.rainbowdev.pocket.libretro.CoreMemory
import com.rainbowdev.pocket.libretro.EngineProcess
import com.rainbowdev.pocket.libretro.FrameCrop
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.GameLoad
import com.rainbowdev.pocket.libretro.LibretroGame
import com.rainbowdev.pocket.libretro.ReadyResult
import com.rainbowdev.pocket.libretro.loadReady
import com.rainbowdev.pocket.libretro.PcHost
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.PcProcessLauncher
import com.rainbowdev.pocket.libretro.RunningClock
import com.rainbowdev.pocket.libretro.StartTyping
import com.rainbowdev.pocket.libretro.TypedStart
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
 * libretro-atari800 (built for the PC by buildPcCore) in pcTest's JVM, as a
 * test's rule: a file of the test's own loaded straight into the engine
 * process, the one game its test class may have ([PcHostTest]), and the
 * screen read from RAM. No ROM files: the core has AltirraOS and Altirra
 * BASIC built in. Without the core (tools/fetch-engines.sh) the test is
 * skipped, saying so.
 */
class AtariOnPc : ExternalResource() {
    private val folders = TemporaryFolder()
    private val core = File(System.getProperty(CORE_PROPERTY).orEmpty())
    private var launched: EngineProcess? = null
    private val folder: File get() = folders.root
    val process: EngineProcess get() = checkNotNull(launched) { "start the game before using its process" }

    override fun apply(base: Statement, description: Description): Statement =
        folders.apply(super.apply(base, description), description)

    override fun before() {
        assumeTrue("no PC build of libretro-atari800 at $core (tools/fetch-engines.sh)", core.isFile)
    }

    override fun after() {
        launched?.close()
    }

    /** [bytes] as the file [name] in the test's folder. */
    fun write(name: String, bytes: ByteArray): File = File(folder, name).apply { writeBytes(bytes) }

    /**
     * Loads [content] with the core's [options], and runs it at
     * [speedPercent] of the Atari's speed (as fast as the PC goes unless
     * told), flat out while any of the core's [loadingLights] is on with
     * [fastLoading].
     */
    fun start(
        content: File,
        options: Map<String, String> = emptyMap(),
        speedPercent: Int = AS_FAST_AS_IT_GOES,
        loadingLights: Set<Int> = emptySet(),
        fastLoading: Boolean = false,
    ) {
        val system = File(folder, "system").apply { mkdirs() }
        start(LibretroGame(content.path, options, system.path, null), speedPercent, loadingLights, fastLoading)
    }

    /** Starts [game], as the family's [AtariMachine] makes one ([start]'s speeds and lights). */
    fun start(
        game: LibretroGame,
        speedPercent: Int = AS_FAST_AS_IT_GOES,
        loadingLights: Set<Int> = emptySet(),
        fastLoading: Boolean = false,
        typing: TypingTable = NO_TYPING,
    ) {
        val saves = File(folder, "saves").apply { mkdirs() }
        val process = PcProcessLauncher().launch {}.also { launched = it }
        assertEquals(ReadyResult.Ready, process.loadReady(GameLoad(core.path, game, saves.path, typing, loadingLights)))
        process.setSpeedPercent(speedPercent)
        process.setFastLoading(fastLoading)
        process.run()
    }

    /**
     * The text screen: 24 rows of 40, a newline after each, from where the
     * display list ([DISPLAY_LIST], the OS's copy of ANTIC's pointer) first
     * loads its memory scan. Null until the display list shows one.
     */
    fun screen(): String? {
        val ram = ram()
        val start = screenMemory(ram) ?: return null
        return (0 until ROWS).joinToString("") { row ->
            (0 until COLUMNS).map { col -> ascii(ram[(start + row * COLUMNS + col) and 0xFFFF]) }.joinToString("") + "\n"
        }
    }

    /** Waits until the screen shows [text]; fails after [timeoutMs] of the PC's time, showing the screen. */
    fun awaitScreen(text: String, timeoutMs: Long = 60_000) {
        try {
            eventually(timeoutMs) { screen()?.takeIf { text in it } }
        } catch (late: IllegalStateException) {
            throw AssertionError("\"$text\" not on screen within $timeoutMs ms:\n${screen()}", late)
        }
    }

    /**
     * [model] started bare, as [AtariMachine] starts it with [roms] as the
     * ROM folder (null: none): BASIC in, the core choosing the OS and BASIC;
     * with [options] changed over its own.
     */
    fun startBare(model: AtariModel, roms: File?, options: Map<String, String> = emptyMap(), os: AtariOs? = null) {
        startGame(model, media = emptyMap(), roms = roms, options = options, os = os)
    }

    /**
     * [model] started with [media] in its slots, as [AtariMachine] starts it
     * with [roms] as the ROM folder (null: none) and the game's [os] (null: AUTO),
     * with [options] changed over its own; [run] is START A PROGRAM's.
     */
    fun startGame(
        model: AtariModel, media: Map<SlotId, String>, roms: File? = null, options: Map<String, String> = emptyMap(),
        os: AtariOs? = null, run: AtariStart? = null
    ) {
        val plan = AtariMachine().game(engineStart(model = model, media = media, romDirectory = roms?.path, romChoice = os, familyStart = run), newFolder())
        val ready = plan as GamePlan.Ready
        start(ready.game.copy(options = ready.game.options + options), typing = ready.keyboard.typing)
        typed = ready.typed
    }

    /** The last [startGame]'s command to type once the Atari is ready (START A PROGRAM's BASIC program), or null. */
    private var typed: TypedStart? = null

    /**
     * Types the last [startGame]'s command as the app does ([StartTyping]):
     * once the screen, read as WORDS reads it ([AtariTextScreen]), shows what
     * it waits for. Fails when it gives up, or within [timeoutMs].
     */
    fun typeTheStart(timeoutMs: Long = 60_000) {
        val command = checkNotNull(typed) { "the start has nothing to type" }
        val keyboard = object : StartTyping.Keyboard {
            override fun screen(): TextGrid? = AtariTextScreen.read(memory, ScreenArea.WHOLE)
            override fun type(keys: ByteArray): Int = process.type(keys)
            override fun remaining(): Int = process.typingRemaining()
        }
        val typing = StartTyping(command, keyboard, RunningClock().apply { start() })
        val outcome = eventually(timeoutMs) { typing.outcome().takeIf { it is ProgramStartOutcome.Ended } }
        assertEquals("the start's command typed:\n${screen()}", ProgramStartOutcome.Ended(StartTyping.TYPED), outcome)
    }

    /** Returns once the Atari has shown [frames] more frames (at most 255), by its own clock (RTCLOK). */
    fun awaitFrames(frames: Int) {
        require(frames in 1..MAX_JIFFIES) { "RTCLOK's last byte counts $MAX_JIFFIES frames" }
        val from = peek(JIFFIES)
        eventually { Unit.takeIf { (peek(JIFFIES) - from) and MAX_JIFFIES >= frames } }
    }

    /** The bytes from [address] to the top of the Atari's 64K, as its CPU sees them. */
    fun top(address: Int): List<Int> = (address..0xFFFF).map(::peek)

    /** A folder of the test's own, for a start's files ([AtariMachine.game]'s folder). */
    fun newFolder(): File = folders.newFolder()

    /** The core's memory as the app reads it: through the host's memory map (patch 0007). */
    val memory = CoreMemory { space, address, size -> process.readMemory(space, address, size) }

    /** The core's whole frame now; null before the first. */
    fun frame(): Frame? = process.snapshotFrame(FrameCrop.NONE)?.let { snapshot ->
        Frame(FrameSize(snapshot[0], snapshot[1]), snapshot.copyOfRange(2, snapshot.size))
    }

    /** A frame's [pixels], a row of [size]'s width after another. */
    class Frame(val size: FrameSize, private val pixels: IntArray) {
        fun at(x: Int, y: Int): Int = pixels[x + y * size.width]
    }

    /** The byte at [address] in the Atari's RAM. */
    fun peek(address: Int): Int = ram()[address].toInt() and 0xFF

    private fun ram(): ByteArray = checkNotNull(PcHost.systemRam()) { "libretro-atari800 shows the Atari's RAM" }

    companion object {
        /** Set by the family's build file for pcTest. */
        const val CORE_PROPERTY = "pocket.atari800.core"

        /** The core's RETRO_LED_TAPE (patch 0002): on while the tape plays. */
        const val LED_TAPE = 0

        /** The emulator thread runs frames back to back. */
        private const val AS_FAST_AS_IT_GOES = 100_000

        /** Nothing typed: these tests press no keys. */
        private val NO_TYPING = TypingTable.of(emptyMap())

        /** RTCLOK's last byte, which the OS counts up each frame. */
        private const val JIFFIES = 0x14
        private const val MAX_JIFFIES = 0xFF

        /** SDLSTL, where the OS keeps the display list's address for ANTIC. */
        private const val DISPLAY_LIST = 0x230
        private const val COLUMNS = 40
        private const val ROWS = 24

        /** The address after the display list's first load-memory-scan instruction. */
        private fun screenMemory(ram: ByteArray): Int? {
            fun byte(at: Int) = ram[at and 0xFFFF].toInt() and 0xFF
            var at = byte(DISPLAY_LIST) or (byte(DISPLAY_LIST + 1) shl 8)
            repeat(MAX_INSTRUCTIONS) {
                val instruction = byte(at)
                val mode = instruction and 0x0F
                when {
                    mode == JUMP -> return null
                    mode != BLANK && instruction and LOAD_MEMORY_SCAN != 0 -> return byte(at + 1) or (byte(at + 2) shl 8)
                    else -> at += 1
                }
            }
            return null
        }

        /** A display list's blank lines before its first mode line, at most. */
        private const val MAX_INSTRUCTIONS = 32
        // ANTIC's display list instructions: the mode in the low four bits.
        private const val BLANK = 0
        private const val JUMP = 1
        private const val LOAD_MEMORY_SCAN = 0x40

        /**
         * One of ANTIC's internal character codes as ASCII: 0 to 63 are
         * ATASCII 32 to 95, 96 to 127 are lower case as they are, graphics
         * are '#'; reversed as plain.
         */
        private fun ascii(code: Byte): Char {
            val c = code.toInt() and 0x7F
            return when {
                c < 64 -> (c + 32).toChar()
                c < 96 -> '#'
                else -> c.toChar()
            }
        }
    }
}
