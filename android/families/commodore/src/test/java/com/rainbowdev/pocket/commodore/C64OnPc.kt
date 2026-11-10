package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.EngineStartResult
import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.engineStart
import com.rainbowdev.pocket.libretro.EngineProcesses
import com.rainbowdev.pocket.libretro.LibretroEngine
import com.rainbowdev.pocket.libretro.PcProcessLauncher
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import java.io.File

/**
 * A game started as the app starts one: [LibretroEngine] with [C64Machine],
 * the files in the slots and the ROM folder, run at the machine's fastest.
 */
class C64OnPc : PcC64() {
    private var started: LibretroEngine? = null
    val engine: LibretroEngine get() = checkNotNull(started) { "start the machine before using its engine" }

    override fun after() {
        started?.stop()
    }

    fun start(media: Map<SlotId, File> = emptyMap(), model: C64Model = C64Model.C64, familyStart: FamilyStart? = null) {
        val engine = LibretroEngine(C64Machine(core.path), EngineProcesses(PcProcessLauncher()), File(folder, "game"), File(folder, "saves"))
        started = engine
        val start = engineStart(model = model, media = media.mapValues { it.value.path }, romDirectory = roms.path, familyStart = familyStart)
        assertEquals(EngineStartResult.Started, engine.start(start))
        engine.setSpeedPercent(model.speeds.presets.last())
        engine.run()
    }

    /** Types [text] as a paste does ('\n' is RETURN), and waits until it's all typed. */
    fun type(text: String) {
        val paste = engine.capabilities.paste!!
        val keys = text.map { if (it == '\n') C64Keyboard.paste.newline else C64Keyboard.paste.key(it)!! }
        paste.start(keys.toByteArray())
        eventually(60_000) { paste.remaining().takeIf { it == -1 } }
    }

    /** Clears the screen, types `LOAD"$",8` and waits for it to finish, then LISTs drive 8's directory. */
    fun listDirectory() {
        type("PRINT CHR$(147)\n")
        type("LOAD\"$\",8\n")
        awaitRows("LOADING", "READY.")
        type("LIST\n")
    }
}
