package com.rainbowdev.pocket.libretro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.concurrent.thread

/** One engine process at a time: a new one only once the last has died. */
class EngineProcessesTest {
    private val launcher = FakeProcessLauncher(diesWhenClosed = false)
    private val processes = EngineProcesses(launcher, closingTimeoutMs = 2_000)

    private fun opened(): FakeEngineProcess {
        val result = processes.open()
        assertTrue("$result", result is OpenResult.Opened)
        return (result as OpenResult.Opened).process as FakeEngineProcess
    }

    @Test
    fun theFirstProcessIsLaunchedAtOnce() {
        opened()
        assertEquals(1, launcher.launched.size)
    }

    @Test
    fun aNewProcessWaitsForTheLastToDie() {
        val first = opened()
        first.close()
        var second: OpenResult? = null
        val opener = thread { second = processes.open() }
        Thread.sleep(200)
        assertTrue("opened before the last process died", opener.isAlive)
        assertEquals(1, launcher.launched.size)

        first.crash()
        opener.join(2_000)
        assertTrue("$second", second is OpenResult.Opened)
        assertEquals(2, launcher.launched.size)
    }

    @Test
    fun aProcessThatNeverDiesKeepsTheNextFromOpening() {
        val quick = EngineProcesses(launcher, closingTimeoutMs = 50)
        quick.open()
        assertEquals(OpenResult.LastStillClosing, quick.open())
        assertEquals(1, launcher.launched.size)
    }

    @Test
    fun aFailedLaunchLeavesNothingToWaitFor() {
        launcher.starts = false
        assertEquals(OpenResult.CouldntStart, processes.open())
        launcher.starts = true
        opened()
    }
}
