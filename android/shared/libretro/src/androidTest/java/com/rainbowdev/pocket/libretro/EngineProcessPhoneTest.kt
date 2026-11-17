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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The engine process on a phone (SHARED_MODULES_DESIGN.md 9.10), with the
 * PC tests' fake core ([FakeCore]) in a real [LibretroService] process:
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
        val size = eventually { process.copyFrame(probe, FrameCrop.NONE, false).takeIf { it.wrongSize }?.size }
        assertEquals(FrameSize(FakeCore.WIDTH, FakeCore.HEIGHT), size)
        val bitmap = Bitmap.createBitmap(FakeCore.WIDTH, FakeCore.HEIGHT, Bitmap.Config.ARGB_8888)
        eventually { process.copyFrame(bitmap, FrameCrop.NONE, true).takeIf { it.copied } }
        val first = FakeCore.frameNumber(bitmap.getPixel(0, 0))
        for (y in 0 until FakeCore.HEIGHT) for (x in 0 until FakeCore.WIDTH) {
            assertEquals("pixel $x,$y", y * FakeCore.WIDTH + x, FakeCore.place(bitmap.getPixel(x, y)))
        }
        eventually {
            bitmap.takeIf { process.copyFrame(it, FrameCrop.NONE, false).copied && FakeCore.frameNumber(it.getPixel(0, 0)) != first }
        }

        val crop = FrameCrop(left = 1, top = 2, right = 3, bottom = 1)
        val shown = crop.of(size)
        assertEquals(shown, eventually { process.copyFrame(bitmap, crop, true).takeIf { it.wrongSize }?.size })
        val cropped = Bitmap.createBitmap(shown.width, shown.height, Bitmap.Config.ARGB_8888)
        eventually { process.copyFrame(cropped, crop, true).takeIf { it.copied } }
        for (y in 0 until shown.height) for (x in 0 until shown.width) {
            val place = (crop.top + y) * FakeCore.WIDTH + crop.left + x
            assertEquals("cropped pixel $x,$y", place, FakeCore.place(cropped.getPixel(x, y)))
        }

        val snapshot = eventually { process.snapshotFrame(FrameCrop.NONE) }
        assertEquals(listOf(FakeCore.WIDTH, FakeCore.HEIGHT), snapshot.take(2))
        snapshot.drop(2).forEachIndexed { i, pixel -> assertEquals("snapshot pixel $i", i, FakeCore.place(pixel)) }
    }

    @Test
    fun keys_joypads_sticks_typing_options_and_reset_reach_the_core() {
        assertEquals(LoadResult.Loaded, process.load(game(options = mapOf(FakeCore.OPTION to "green"))))
        process.run()
        process.key(RETROK_RETURN, true)
        process.joypad(1, 0b1_0001)
        process.analog(1, 0, -32768, 12345)
        assertEquals(1, process.type(byteArrayOf('A'.code.toByte())))
        eventually { process.typingRemaining().takeIf { it == -1 } }
        process.reset()

        val ram = eventually { ram().takeIf { it.joypad(1) == 0b1_0001 && it.keys.size >= 5 } }
        assertEquals("green", ram.option)
        assertEquals(1, ram.resets)
        assertEquals("the left stick", -32768 to 12345, ram.analog(1, 0))
        assertTrue(ram.keys.contains(RETROK_RETURN to true))
        assertEquals(
            listOf(RETROK_LSHIFT to true, RETROK_A to true, RETROK_A to false, RETROK_LSHIFT to false),
            ram.keys.filter { it.first != RETROK_RETURN }
        )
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
        eventually { process.lights().takeIf { it == 1 shl FakeCore.DRIVE_LIGHT } }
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
        val bitmap = Bitmap.createBitmap(FakeCore.WIDTH, FakeCore.HEIGHT, Bitmap.Config.ARGB_8888)
        eventually { process.copyFrame(bitmap, FrameCrop.NONE, false).takeIf { it.copied } }

        val crash = File(folder, FakeCore.CRASH).apply { writeText("") }
        assertEquals(MediaResult.Gone, process.insert(crash.path))
        assertTrue(process.gone)
        assertEquals(SaveStateResult.NotRunning, process.saveState(File(folder, "after.state").path))
        assertTrue(process.copyFrame(bitmap, FrameCrop.NONE, true).copied)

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
        val typing = TypingTable.of(mapOf('A'.code to KeyStroke(RETROK_A, RETROK_LSHIFT)))
        return GameLoad(FakeCore.LIBRARY, LibretroGame(content.path, options, folder.path, null), saves.path, typing)
    }

    private fun ram(): FakeCore.Ram {
        val state = File(folder, "ram.state")
        assertEquals(SaveStateResult.Done, process.saveState(state.path))
        return FakeCore.Ram(state.readBytes())
    }

    private fun runningProcesses(): List<ActivityManager.RunningAppProcessInfo> =
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).runningAppProcesses.orEmpty()

    private companion object {
        /** One for every test, as an app has one: each test's process must die before the next starts. */
        val processes = EngineProcesses(AppProcessLauncher(InstrumentationRegistry.getInstrumentation().targetContext))

        const val RETROK_RETURN = 13
        const val RETROK_A = 97
        const val RETROK_LSHIFT = 304
    }
}
