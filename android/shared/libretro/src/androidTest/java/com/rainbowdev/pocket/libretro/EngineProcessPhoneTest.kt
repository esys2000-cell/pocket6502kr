package com.rainbowdev.pocket.libretro

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Process
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.SaveStateResult
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The engine process on a phone (SHARED_MODULES_DESIGN.md 9.10), with the
 * PC tests' fake core (fake_core.h) in a real [LibretroService] process:
 * what only a phone can show. The core's RAM is seen through save states
 * (a state is the RAM), its picture through the shared frames.
 */
@RunWith(AndroidJUnit4::class)
class EngineProcessPhoneTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val folder = File(context.filesDir, "libretro-check")
    private lateinit var process: EngineProcess

    @Before
    fun setUp() {
        folder.deleteRecursively()
        folder.mkdirs()
        process = opened()
    }

    @After
    fun tearDown() {
        process.close()
        eventually { process.gone.takeIf { it } }
    }

    @Test
    fun a_game_runs_in_a_process_of_its_own_and_its_frames_reach_the_app() {
        assertEquals(LoadResult.Loaded, process.load(game()))
        process.run()

        val engine = runningProcesses().single { it.processName == "${context.packageName}:libretro" }
        assertNotEquals(Process.myPid(), engine.pid)

        val probe = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        val size = eventually { process.copyFrame(probe, false).takeIf { it.wrongSize }?.size }
        assertEquals(FrameSize(FAKE_WIDTH, FAKE_HEIGHT), size)
        val bitmap = Bitmap.createBitmap(FAKE_WIDTH, FAKE_HEIGHT, Bitmap.Config.ARGB_8888)
        eventually { process.copyFrame(bitmap, true).takeIf { it.copied } }
        val first = frameNumber(bitmap.getPixel(0, 0))
        for (y in 0 until FAKE_HEIGHT) for (x in 0 until FAKE_WIDTH) {
            assertEquals("pixel $x,$y", y * FAKE_WIDTH + x, place(bitmap.getPixel(x, y)))
        }
        eventually { bitmap.takeIf { process.copyFrame(it, false).copied && frameNumber(it.getPixel(0, 0)) != first } }

        val snapshot = eventually { process.snapshotFrame() }
        assertEquals(listOf(FAKE_WIDTH, FAKE_HEIGHT), snapshot.take(2))
        snapshot.drop(2).forEachIndexed { i, pixel -> assertEquals("snapshot pixel $i", i, place(pixel)) }
    }

    @Test
    fun keys_joypads_typing_options_and_reset_reach_the_core() {
        assertEquals(LoadResult.Loaded, process.load(game(options = mapOf("fake_colour" to "green"))))
        process.run()
        process.key(RETROK_RETURN, true)
        process.joypad(1, 0b1_0001)
        assertEquals(1, process.type(byteArrayOf('A'.code.toByte())))
        eventually { process.typingRemaining().takeIf { it == -1 } }
        process.reset()

        val ram = eventually { ram().takeIf { it.joypad(1) == 0b1_0001 && it.keys.size >= 5 } }
        assertEquals("green", ram.option)
        assertEquals(1, ram.resets)
        assertTrue(ram.keys.contains(RETROK_RETURN to true))
        assertEquals(
            listOf(RETROK_LSHIFT to true, RETROK_A to true, RETROK_A to false, RETROK_LSHIFT to false),
            ram.keys.filter { it.first != RETROK_RETURN }
        )

        process.setOption("fake_colour", "red")
        eventually { ram().takeIf { it.option == "red" } }
    }

    @Test
    fun a_state_saved_to_a_file_loads_back() {
        assertEquals(LoadResult.Loaded, process.load(game()))
        process.run()
        process.reset()
        val saved = File(folder, "one.state")
        assertEquals(SaveStateResult.Done, process.saveState(saved.path))
        process.reset()
        assertEquals(2, ram().resets)

        assertEquals(SaveStateResult.Done, process.loadState(saved.path))
        assertEquals(1, ram().resets)
        assertEquals(SaveStateResult.NoFile, process.loadState(File(folder, "none.state").path))
        assertTrue(process.saveState("/proc/not-writable/x.state") is SaveStateResult.NotWritten)
    }

    @Test
    fun media_goes_in_and_out_of_the_core_and_its_light_reaches_the_app() {
        assertEquals(LoadResult.Loaded, process.load(game()))
        process.run()
        eventually { process.lights().takeIf { it == 1 shl FAKE_DRIVE_LIGHT } }
        val disk = File(folder, "two.d64").apply { writeText("a disk") }

        assertEquals(MediaResult.Done, process.insert(disk.path))
        assertTrue(process.insert(File(folder, "missing.d64").path) is MediaResult.Refused)
        assertEquals(MediaResult.Done, process.eject())
        eventually { process.lights().takeIf { it == 0 } }
    }

    @Test
    fun a_closed_game_ends_its_process_and_the_next_game_gets_a_new_one() {
        assertEquals(LoadResult.Loaded, process.load(game()))
        process.run()
        process.close()
        eventually { process.gone.takeIf { it } }

        process = opened()
        assertEquals(LoadResult.Loaded, process.load(game()))
    }

    @Test
    fun a_core_that_crashes_ends_only_its_process_and_the_picture_stays() {
        assertEquals(LoadResult.Loaded, process.load(game()))
        process.run()
        val bitmap = Bitmap.createBitmap(FAKE_WIDTH, FAKE_HEIGHT, Bitmap.Config.ARGB_8888)
        eventually { process.copyFrame(bitmap, false).takeIf { it.copied } }

        val crash = File(folder, "crash").apply { writeText("") }
        assertEquals(MediaResult.Gone, process.insert(crash.path))
        assertTrue(process.gone)
        assertEquals(SaveStateResult.NotRunning, process.saveState(File(folder, "after.state").path))
        assertTrue(process.copyFrame(bitmap, true).copied)

        process = opened()
        assertEquals(LoadResult.Loaded, process.load(game()))
    }

    private fun opened(): EngineProcess {
        val result = processes.open()
        assertTrue("opened: $result", result is OpenResult.Opened)
        return (result as OpenResult.Opened).process
    }

    private fun game(options: Map<String, String> = emptyMap()): GameLoad {
        val content = File(folder, "game.txt").apply { writeText("one\ntwo\n") }
        val saves = File(folder, "saves").apply { mkdirs() }
        val typing = TypingTable.of(mapOf('A'.code to TypingStroke(RETROK_A, RETROK_LSHIFT)))
        return GameLoad(FAKE_CORE, LibretroGame(content.path, options, folder.path, null), saves.path, typing)
    }

    private fun ram(): FakeRam {
        val state = File(folder, "ram.state")
        assertEquals(SaveStateResult.Done, process.saveState(state.path))
        return FakeRam(state.readBytes())
    }

    private fun runningProcesses(): List<ActivityManager.RunningAppProcessInfo> =
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).runningAppProcesses.orEmpty()

    /** The fake core's RAM (fake_core.h's fake_ram), as a save state holds it. */
    private class FakeRam(bytes: ByteArray) {
        private val ram = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val resets = ram.getInt(4)
        fun joypad(port: Int) = ram.getShort(24 + 2 * port).toInt() and 0xFFFF
        val option = String(bytes, 32, 16, Charsets.US_ASCII).substringBefore('\u0000')
        val keys = List(ram.getInt(48)) { i -> (ram.getShort(52 + 8 * i).toInt() and 0xFFFF) to (bytes[54 + 8 * i] != 0.toByte()) }
    }

    private companion object {
        /** One for every test, as an app has one: each test's process must die before the next starts. */
        val processes = EngineProcesses(AppProcessLauncher(InstrumentationRegistry.getInstrumentation().targetContext))

        const val FAKE_CORE = "libfake_libretro.so"
        const val FAKE_WIDTH = 16
        const val FAKE_HEIGHT = 8
        const val FAKE_DRIVE_LIGHT = 1
        const val RETROK_RETURN = 13
        const val RETROK_A = 97
        const val RETROK_LSHIFT = 304

        /** The fake's pixel: its frame's number (12 bits) above its place in the picture. */
        fun place(pixel: Int) = pixel and 0xFFF
        fun frameNumber(pixel: Int) = (pixel ushr 12) and 0xFFF

        fun <T : Any> eventually(timeoutMs: Long = 5_000, probe: () -> T?): T {
            val until = System.currentTimeMillis() + timeoutMs
            while (true) {
                probe()?.let { return it }
                check(System.currentTimeMillis() < until) { "not within $timeoutMs ms" }
                Thread.sleep(20)
            }
        }
    }
}
