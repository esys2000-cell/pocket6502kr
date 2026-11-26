package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.media.LhaArchive
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Real WHDLoad games, read as the app reads them: a spread of WHDownload's,
 * fetched by tools/amiga/sample_whdload.py into the online library tools'
 * cache (property pocket.amiga.whdloadSample). Each has a program to start,
 * its slave in the archive, and only arguments WHDLoad takes
 * ([WhdloadOptions]). The tool types left out are printed, to see what real
 * icons carry. Skips without the sample.
 */
class AmigaWhdloadSampleTest {
    private val sample = File(System.getProperty("pocket.amiga.whdloadSample").orEmpty())
        .listFiles { f -> f.name.endsWith(".lha", ignoreCase = true) }.orEmpty().sortedBy { it.name }

    @Test
    fun everySampledGameHasAProgramToStartWithArgumentsWhdloadTakes() {
        assumeTrue("no WHDLoad sample (python3 tools/amiga/sample_whdload.py)", sample.isNotEmpty())
        val noProgram = mutableListOf<String>()
        val leftOut = sortedMapOf<String, MutableSet<String>>(String.CASE_INSENSITIVE_ORDER)
        for (file in sample) {
            val lha = LhaArchive(file)
            val programs = AmigaWhdloadGame(lha).programs
            if (programs.isEmpty()) noProgram += file.name
            programs.forEach { program ->
                assertTrue("${file.name}: ${program.slave} is in the archive", lha.find(program.slave) != null)
                val known = WhdloadOptions.all.keys
                assertTrue("${file.name}: ${program.arguments}", program.arguments.all { it.substringBefore('=') in known })
            }
            lha.entries.filter { it.path.endsWith(".info", ignoreCase = true) && it.size < 256 * 1024 }
                .mapNotNull { AmigaIcon.read(lha.read(it)) }.filter { it.runsWhdload }
                .flatMap { it.settings }.filter { WhdloadOptions.argument(it) == null }
                .forEach { leftOut.getOrPut(it.substringBefore('=').take(40)) { sortedSetOf() } += file.name }
        }
        println("WHDLoad sample: ${sample.size} games, ${noProgram.size} with no program: $noProgram")
        leftOut.forEach { (key, games) -> println("  left out: $key (${games.size}: ${games.take(3)})") }
        assertTrue("every game has a program to start: not $noProgram", noProgram.isEmpty())
    }
}
