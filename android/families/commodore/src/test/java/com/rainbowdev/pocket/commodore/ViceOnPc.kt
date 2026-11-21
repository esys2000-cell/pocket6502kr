package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.libretro.EngineProcess
import com.rainbowdev.pocket.libretro.GameLoad
import com.rainbowdev.pocket.libretro.LibretroGame
import com.rainbowdev.pocket.libretro.ReadyResult
import com.rainbowdev.pocket.libretro.loadReady
import com.rainbowdev.pocket.libretro.PcProcessLauncher
import org.junit.Assert.assertEquals
import java.io.File

/**
 * The core with no family code between: a game file of the test's own
 * loaded straight into the engine process, run as fast as the PC goes.
 */
class ViceOnPc : PcC64() {
    private var launched: EngineProcess? = null
    val process: EngineProcess get() = checkNotNull(launched) { "start the game before using its process" }

    override fun after() {
        launched?.close()
    }

    /** Loads [content] with the core's [options], and runs it as fast as the PC goes. */
    fun start(content: File, options: Map<String, String> = emptyMap()) {
        val system = systemFolder()
        val saves = File(folder, "saves").apply { mkdirs() }
        val game = LibretroGame(content.path, options, system.path, null)
        val process = PcProcessLauncher().launch {}.also { launched = it }
        assertEquals(ReadyResult.Ready, process.loadReady(GameLoad(core.path, game, saves.path, TestRoms.keyboard.typing)))
        process.setSpeedPercent(AS_FAST_AS_IT_GOES)
        process.run()
    }

    /**
     * Presses and lets go of the key [retrok], held a few of the C64's
     * keyboard scans and then left up as long. VICE puts each key change into
     * the keyboard matrix up to a frame late, at random (`keyboard.c`), so a
     * key pressed again a frame after it was let go can be up between two of
     * the KERNAL's scans and read as still held.
     */
    fun press(retrok: Int) {
        process.key(retrok, true)
        awaitC64Time(KEY_SECONDS)
        process.key(retrok, false)
        awaitC64Time(KEY_SECONDS)
    }

    /**
     * Holds the key [modifier] (SHIFT, say) while [keys] are pressed, down a
     * few scans before them and up a few after. The core hands one frame's
     * key changes to VICE in RETROK order, so a modifier pressed with its key
     * can reach the matrix after it.
     */
    fun holding(modifier: Int, keys: () -> Unit) {
        process.key(modifier, true)
        awaitC64Time(KEY_SECONDS)
        keys()
        process.key(modifier, false)
        awaitC64Time(KEY_SECONDS)
    }

    /** Every ROM where vice-libretro looks for it. */
    private fun systemFolder(): File {
        val system = File(folder, "system")
        for (rom in C64Roms.catalog.specs) {
            roms.resolve(rom.canonicalName).copyTo(system.resolve("${C64Roms.placeOf(rom)}/${rom.canonicalName}"))
        }
        return system
    }

    companion object {
        const val RETROK_RETURN = 13
        /** RetroPad 0, which vice-libretro gives the C64's joystick port 2 by default. */
        const val STICK = 0
        const val JOYPAD_B = 0
        const val JOYPAD_UP = 4
        const val JOYPAD_DOWN = 5
        const val JOYPAD_LEFT = 6
        const val JOYPAD_RIGHT = 7

        // VICE's JoyPortNDevice numbers, as vice_joyport1_device and vice_joyport2_device take them (patch 0004).
        const val PORT_NOTHING = "0"
        const val PORT_JOYSTICK = "1"
        const val PORT_PADDLES = "2"
        const val PORT_1351 = "3"

        /** How long a key stays down, and then up: six of the KERNAL's keyboard scans. */
        private const val KEY_SECONDS = 0.1

        /** The emulator thread runs frames back to back. */
        private const val AS_FAST_AS_IT_GOES = 100_000
    }
}
