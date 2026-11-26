package com.pocket6502.screenshots

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Takes the help page's screenshots (docs/help) on a phone with the
 * games in its library. Run by tools/screenshots.bat, which backs up the
 * app's data first and restores it after: the tour changes settings,
 * profiles and the library as it goes.
 *
 * Each [Scene] starts the app afresh and saves one or more shots, named as
 * in docs/screenshots (the plain versions: callouts are added by hand).
 * A scene that fails is reported and the tour goes on. To take only some:
 * `-e shots 05,16` (name prefixes); the C64's are all `c64-`, the Atari's
 * `atari-` and the Amiga's `amiga-`, so `-e shots amiga` takes the Amiga's alone.
 *
 * Game titles are matched against the library's cards (contains, any case).
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTour {

    private val scenes = AppleScenes.scenes + C64Scenes.scenes + AtariScenes.scenes + AmigaScenes.scenes

    @Test
    fun takeHelpScreenshots() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(context.getExternalFilesDir(null), "screenshots").apply {
            deleteRecursively()
            mkdirs()
        }
        val wanted = InstrumentationRegistry.getArguments().getString("shots")
            ?.split(",")?.map(String::trim)?.filter(String::isNotEmpty)
        val tour = TourDriver(dir)
        val report = mutableListOf<String>()
        for (scene in scenes) {
            if (wanted != null && scene.shots.none { shot -> wanted.any(shot::startsWith) }) continue
            val result = runCatching { tour.(scene.run)() }
            val missing = scene.shots.filterNot { File(dir, "$it.jpg").exists() }
            result.exceptionOrNull()?.let { error ->
                // What the screen showed when it went wrong, and what the tour could see of it.
                runCatching { tour.shot("FAILED-${scene.shots.first()}") }
                runCatching { tour.dumpScreen("FAILED-${scene.shots.first()}") }
                report += "FAILED ${missing.joinToString()}: ${error.message ?: error.javaClass.simpleName}"
                Log.e(TourDriver.TAG, "scene ${scene.shots.first()} failed", error)
            }
        }
        tour.close()
        val taken = dir.listFiles().orEmpty().map { it.name }.filterNot { it.startsWith("FAILED") }.sorted()
        File(dir, "report.txt").writeText(
            (listOf("${taken.size} screenshots:") + taken + listOf("") + report.ifEmpty { listOf("No failures.") })
                .joinToString("\n")
        )
        assertTrue(report.joinToString("\n"), report.isEmpty())
    }
}
