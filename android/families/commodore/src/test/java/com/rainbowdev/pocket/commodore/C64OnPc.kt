package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.EngineStartResult
import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.engineStart
import com.rainbowdev.pocket.libretro.EngineProcesses
import com.rainbowdev.pocket.libretro.LibretroEngine
import com.rainbowdev.pocket.libretro.PcHost
import com.rainbowdev.pocket.libretro.PcProcessLauncher
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import java.io.File

/**
 * A game started as the app starts one: [LibretroEngine] with [C64Machine],
 * the files in the slots and the ROM folder, run at the machine's fastest
 * unless the test gives a speed, with SYS → FAST LOADING as the app's.
 */
class C64OnPc : PcC64() {
    private var started: LibretroEngine? = null
    val engine: LibretroEngine get() = checkNotNull(started) { "start the machine before using its engine" }

    override fun after() {
        started?.stop()
    }

    fun start(
        media: Map<SlotId, File> = emptyMap(),
        model: C64Model = C64Model.C64,
        familyStart: FamilyStart? = null,
        controlPorts: ControlPorts = C64Model.PORTS.default,
        speedPercent: Int = model.speeds.presets.last(),
        fastLoading: Boolean = false
    ) {
        val engine = LibretroEngine(C64Machine(core.path), EngineProcesses(PcProcessLauncher()), File(folder, "game"), File(folder, "saves"))
        started = engine
        val start = engineStart(model = model, media = media.mapValues { it.value.path }, romDirectory = roms.path, familyStart = familyStart, controlPorts = controlPorts)
        assertEquals(EngineStartResult.Started, engine.start(start))
        engine.setSpeedPercent(speedPercent)
        engine.capabilities.fastLoading?.set(fastLoading)
        engine.run()
    }

    /** Types [text] as a paste does in upper case and graphics ('\n' is RETURN), and waits until it's all typed. */
    fun type(text: String) {
        val paste = engine.capabilities.paste!!
        paste.start(TestRoms.typed(text))
        eventually(60_000) { paste.remaining().takeIf { it == -1 } }
    }

    /** Waits until the frame the app shows is [size], and gives it. */
    fun awaitFrame(size: FrameSize): Frame {
        try {
            return eventually(30_000) { frame()?.takeIf { it.size == size } }
        } catch (late: IllegalStateException) {
            throw AssertionError("the frame stayed ${frame()?.size}, not $size", late)
        }
    }

    /** Waits until a frame the app shows is [what] ([check]), and gives it. */
    fun awaitFrame(what: String, check: (Frame) -> Boolean): Frame {
        try {
            return eventually(30_000) { frame()?.takeIf(check) }
        } catch (late: IllegalStateException) {
            throw AssertionError("no frame was $what", late)
        }
    }

    private fun frame(): Frame? =
        engine.snapshotFrame()?.let { Frame(FrameSize(it.width, it.height), it.frame.copyOfRange(2, it.frame.size)) }

    /**
     * In a frame with the border shown, the screen is where hiding the border
     * crops to: the background's colour at its corners, the border's just
     * outside them. The screen's corners must be blank, as at BASIC's READY.
     */
    fun assertScreenInsideBorder(model: C64Model) {
        val whole = awaitFrame(engine.frameSize(model, showBorder = true))
        val crop = C64Machine().border.crop(model)
        val left = crop.left
        val top = crop.top
        val right = whole.size.width - crop.right - 1
        val bottom = whole.size.height - crop.bottom - 1
        val border = whole.at(0, 0)
        val background = whole.at(whole.size.width / 2, whole.size.height / 2)
        assertNotEquals("the border and the background are different colours", border, background)
        for ((x, y) in listOf(left to top, right to top, left to bottom, right to bottom)) {
            assertEquals("the screen at $x,$y", background, whole.at(x, y))
            val outsideX = if (x == left) x - 1 else x + 1
            val outsideY = if (y == top) y - 1 else y + 1
            assertEquals("the border at $outsideX,$outsideY", border, whole.at(outsideX, outsideY))
        }
    }

    /** The pixels' shape the engine gives [model] is the one VICE's own geometry says. */
    fun assertPixelAspectIsVices(model: C64Model) {
        assertEquals("${model.label}'s pixels", PcHost.pixelAspect(), engine.pixelAspect(model).toDouble(), 1e-5)
    }

    /** Clears the screen, types `LOAD"$",8` and waits for it to finish, then LISTs drive 8's directory. */
    fun listDirectory() {
        type("PRINT CHR$(147)\n")
        type("LOAD\"$\",8\n")
        awaitRows("LOADING", "READY.")
        type("LIST\n")
    }
}

/** A frame as the app shows it: ARGB pixels, row by row. */
class Frame(val size: FrameSize, private val pixels: IntArray) {
    fun at(x: Int, y: Int): Int = pixels[y * size.width + x]
}
