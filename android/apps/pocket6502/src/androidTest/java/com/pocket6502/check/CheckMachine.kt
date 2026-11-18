package com.pocket6502.check

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import com.pocket6502.apple.core.AppleEngines
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.core.AppleSlots
import com.pocket6502.apple.core.KegsBridge
import com.rainbowdev.pocket.core.Capabilities
import com.rainbowdev.pocket.core.Engine
import com.rainbowdev.pocket.core.EngineStart
import com.rainbowdev.pocket.core.FrameCopy
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.MachineController
import com.rainbowdev.pocket.core.StartResult
import com.rainbowdev.pocket.core.StartSettings
import com.rainbowdev.pocket.input.PasteText
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import java.io.File
import java.util.concurrent.Executors

/**
 * The real engines, driven as the app drives them ([MachineController] over
 * [AppleEngines.switch]) with no screen: boots a model to its BASIC prompt
 * from [PromptDisk], types, pastes and reads the text screen back.
 *
 * Works in the test's own cache folder; only the IIgs's battery RAM
 * (KEGS's config.kegs in the app's files) is shared with the app, which
 * tools/check.bat backs up and puts back.
 */
class CheckMachine : AutoCloseable {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val control: ExecutorCoroutineDispatcher =
        Executors.newSingleThreadExecutor { Thread(it, "CheckControl") }.asCoroutineDispatcher()
    private val engine: Engine = AppleEngines(KegsBridge(File(context.filesDir, "kegs"))).switch()
    val controller = MachineController(engine, control)

    val workDir: File = File(context.cacheDir, "check").apply {
        deleteRecursively()
        mkdirs()
    }
    var model: AppleModel = AppleModel.DEFAULT
        private set
    var showBorder = true
        private set

    /** Each key press's own token ([com.rainbowdev.pocket.core.KeyboardPort.keyDown]). */
    private var nextToken = 1L

    val capabilities: Capabilities get() = engine.capabilities

    /** Starts [model] on [PromptDisk] in D1 and waits for BASIC's prompt; skipped without its ROMs. */
    fun bootToPrompt(model: AppleModel, showBorder: Boolean = true) {
        CheckRoms.assume(model)
        val disk = PromptDisk.write(File(workDir, "prompt-${model.name}.dsk"))
        val result = runBlocking {
            controller.exclusive {
                controller.start(
                    EngineStart(
                        model = model,
                        media = mapOf(AppleSlots.D1.id to disk.absolutePath),
                        romDirectory = CheckRoms.directory.absolutePath,
                        settings = StartSettings(
                            videoMode = model.videoModes.firstOrNull(),
                            speedPercent = 100,
                            speakerVolumePercent = 0,
                            soundCardVolumePercent = 0,
                            audioMuted = true,
                            showBorder = showBorder
                        ),
                        romChoice = CheckRoms.romChoice(model)
                    )
                )
            }
        }
        if (result is StartResult.NotStarted) fail("${model.label} didn't start: ${result.problem}")
        this.model = model
        this.showBorder = showBorder
        waitForScreen("${model.label}'s BASIC prompt", BOOT_MS, PromptDisk::atPrompt)
    }

    /** The text screen's lines, or null when there's no text to read (graphics, nothing running). */
    fun screen(): List<String>? {
        val text = capabilities.textScreen?.read() ?: return null
        return (0 until text.screenRows).map(text::line)
    }

    /** Waits up to [timeoutMs] for the text screen to satisfy [ready]; fails with what's on it if not. */
    fun waitForScreen(what: String, timeoutMs: Long = TYPE_MS, ready: (String) -> Boolean): String {
        val end = System.currentTimeMillis() + timeoutMs
        var last: List<String>? = null
        while (System.currentTimeMillis() < end) {
            last = screen()
            val text = last?.joinToString("\n")
            if (text != null && ready(text)) return text
            Thread.sleep(POLL_MS)
        }
        throw AssertionError("No $what within ${timeoutMs / 1000} s. Screen:\n${last?.joinToString("\n") { it.trimEnd() } ?: "(no text)"}")
    }

    /** Waits for BASIC's prompt on a screen that has stopped changing (a reset or boot is over). */
    fun waitForSettledPrompt(timeoutMs: Long) {
        var last: String? = null
        var since = System.currentTimeMillis()
        waitForScreen("a settled prompt", timeoutMs) { screen ->
            val now = System.currentTimeMillis()
            if (screen != last) {
                last = screen
                since = now
            }
            PromptDisk.atPrompt(screen) && now - since >= SETTLED_MS
        }
    }

    /** Types [line] and RETURN on the machine's keyboard, a key at a time. */
    fun type(line: String) {
        val keys = capabilities.keyboard ?: return fail("${model.label} has no keyboard port")
        for (c in "$line\r") {
            val token = nextToken++
            keys.keyDown(token, c.code)
            Thread.sleep(KEY_MS)
            keys.keyUp(token)
            Thread.sleep(KEY_MS)
        }
    }

    /** Pastes [text] as INPUT → PASTE does, and waits for the machine to take it all. */
    fun paste(text: String) {
        val port = capabilities.paste ?: return fail("${model.label} has no paste port")
        val encoder = capabilities.keyboardNow?.read()?.paste ?: return fail("${model.label} doesn't show its keyboard")
        val prepared = PasteText.prepare(text, encoder.switch?.startsOn == true, encoder)
        assertTrue("paste refused", port.start(prepared.keys) >= 0)
        val end = System.currentTimeMillis() + TYPE_MS
        while (port.remaining() > 0 && System.currentTimeMillis() < end) Thread.sleep(POLL_MS)
        assertTrue("paste not finished: ${port.remaining()} left", port.remaining() <= 0)
    }

    /** Types `PRINT [expression]` and waits for [answer] on a line of its own. */
    fun printAndExpect(expression: String, answer: String) {
        type("PRINT $expression")
        waitForScreen("\"$answer\" for PRINT $expression") { screenHasLine(it, answer) }
    }

    /** Clears the screen (HOME) and waits for it to be empty but for the prompt. */
    fun home() {
        type("HOME")
        waitForScreen("a cleared screen") { it.lines().count { line -> line.isNotBlank() } <= 1 }
    }

    /**
     * Copies a frame into a bitmap of [size], waiting for one drawn at that size
     * (one from before a change may still be the latest). [Frame.answer] is
     * [Engine.copyFrame]'s last answer: [Frame.expected] when it fitted.
     */
    fun copyFrame(size: FrameSize): Frame {
        val frame = Frame(size, Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888))
        val end = System.currentTimeMillis() + FRAME_MS
        while (System.currentTimeMillis() < end) {
            frame.answer = controller.frames.copyFrame(frame.bitmap, true)
            if (frame.answer == frame.expected) break
            Thread.sleep(POLL_MS)
        }
        return frame
    }

    class Frame(val size: FrameSize, val bitmap: Bitmap) {
        /** What [Engine.copyFrame] answers for a frame that fits [bitmap]. */
        val expected = FrameCopy.copied(size)
        var answer = FrameCopy.NONE
    }

    fun frameSize(): FrameSize = controller.frameSize(model, showBorder)

    /** Runs [block] on the running machine's engine, as a setting change does ([MachineController.ifAlive]). */
    fun <T : Any> onEngine(block: Engine.() -> T): T =
        controller.ifAlive(block) ?: throw AssertionError("no machine running")

    override fun close() {
        runBlocking { controller.exclusive { controller.stop() } }
        control.close()
        workDir.deleteRecursively()
    }

    companion object {
        const val BOOT_MS = 30_000L
        const val TYPE_MS = 10_000L
        const val FRAME_MS = 3_000L
        const val POLL_MS = 100L
        const val KEY_MS = 40L
        /** A screen unchanged this long has finished booting or resetting. */
        const val SETTLED_MS = 1_500L

        fun screenHasLine(screen: String, text: String) = screen.lines().any { it.trim() == text }
    }
}
