package com.rainbowdev.pocket.libretro

import java.io.File

/**
 * The fake core's game in pcTest's JVM, the one its test class may have
 * ([PcHostTest]): launched as a family's would be, with its RAM read
 * straight from the host.
 */
class FakeCoreOnPc(private val folder: File) {
    @Volatile var toldGone = false
        private set
    val process: EngineProcess = PcProcessLauncher().launch { toldGone = true }

    /**
     * The game: a list of two disk names, or [lines] (fake_core.h);
     * [loadingLights] and [framePacing] as [GameLoad]'s.
     */
    fun load(
        options: Map<String, String> = emptyMap(),
        lines: List<String> = listOf("one", "two"),
        loadingLights: Set<Int> = emptySet(),
        framePacing: FramePacing = FramePacing.HOST
    ): LoadResult {
        val content = File(folder, "game.txt").apply { writeText(lines.joinToString("\n", postfix = "\n")) }
        val saves = File(folder, "saves").apply { mkdirs() }
        val typing = TypingTable.of(mapOf('A'.code to KeyStroke(RETROK_A, RETROK_LSHIFT)))
        val core = PcHost.library(FakeCore.LIBRARY).path
        return process.load(GameLoad(core, LibretroGame(content.path, options, folder.path, null), saves.path, typing, loadingLights, framePacing))
    }

    /** A file to insert, named [name]: the fake core keeps only its path. */
    fun disk(name: String): String = File(folder, name).apply { writeText(name) }.path

    fun ram(): FakeCore.Ram = FakeCore.Ram(checkNotNull(PcHost.systemRam()) { "the fake core shows its RAM" })

    companion object {
        const val RETROK_RETURN = 13
        const val RETROK_A = 97
        const val RETROK_LSHIFT = 304
    }
}
