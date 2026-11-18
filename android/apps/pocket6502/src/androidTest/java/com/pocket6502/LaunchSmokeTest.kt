package com.pocket6502

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pocket6502.apple.input.AppleKeyboardFamily
import com.pocket6502.ui.MainActivity
import com.rainbowdev.pocket.ui.EmulatorViewModel
import com.rainbowdev.pocket.ui.PastePreview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs on a phone (see tools/smoke.bat). Catches what the JVM unit tests
 * can't: the app crashing as it starts, e.g. EmulatorViewModel failing
 * to build because its native core only loads on Android.
 */
@RunWith(AndroidJUnit4::class)
class LaunchSmokeTest {

    @Test
    fun appStartsAndKeepsRunning() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            // Give startup work (ROM checks, session offer, first frames) time to fail.
            Thread.sleep(SETTLE_MS)
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            // The game picture's surface was created and its render loop started.
            assertTrue("render thread not running", renderThreadAlive())
        }
    }

    @Test
    fun renderThreadStopsInBackgroundAndRestarts() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            Thread.sleep(SETTLE_MS)
            assertTrue("render thread not running", renderThreadAlive())
            // Going to the background destroys the surface: drawing must stop.
            scenario.moveToState(Lifecycle.State.CREATED)
            Thread.sleep(STEP_MS)
            assertFalse("render thread still running in background", renderThreadAlive())
            // Back in front: a new surface, a new render loop.
            scenario.moveToState(Lifecycle.State.RESUMED)
            Thread.sleep(STEP_MS)
            assertTrue("render thread didn't restart", renderThreadAlive())
        }
    }

    private fun renderThreadAlive() =
        Thread.getAllStackTraces().keys.any { it.name == "EmulatorRender" && it.isAlive }

    @Test
    fun popupsSurviveTheScreenBeingRebuilt() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { emulatorViewModel(it).pastePreview = PASTE }
            // What Android does when it can't apply a change in place.
            scenario.recreate()
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            scenario.onActivity {
                val viewModel = emulatorViewModel(it)
                assertEquals(PASTE, viewModel.pastePreview)
                viewModel.pastePreview = null
            }
        }
    }

    private fun emulatorViewModel(activity: MainActivity) =
        ViewModelProvider(activity)[EmulatorViewModel::class.java]

    private companion object {
        const val SETTLE_MS = 5_000L
        const val STEP_MS = 1_500L
        /** Any machine's preview will do: the Apple IIe's. */
        val PASTE = PastePreview("PRINT \"SMOKE TEST\"", AppleKeyboardFamily.APPLE_IIE.now.paste)
    }
}
