package com.rainbowdev.pocket.core

import com.rainbowdev.pocket.saves.MachineRig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class MachineScreenTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val rig = MachineRig()
    /** Writes the frame's size as the "JPEG", or nothing when [failWrite]. */
    private var failWrite = false
    private val screen = MachineScreen(rig.machine, writePicture = { frame, path ->
        if (failWrite) false else { File(path).writeText("${frame[0]}x${frame[1]}"); true }
    }, io = Dispatchers.Unconfined)

    @After
    fun tearDown() = rig.close()

    private fun running() = runBlocking {
        rig.boot.bootDrives(null, romChoice = null)
        rig.engine.frame = intArrayOf(2, 1, 0, 0)
    }

    @Test
    fun nothingRunningIsNoPictureAndNoText() = runBlocking {
        rig.engine.frame = intArrayOf(2, 1, 0, 0)
        assertFalse(screen.savePicture(File(tmp.root, "pic.jpg").path))
        assertNull(screen.readText())
    }

    @Test
    fun aPictureReplacesTheOldOneOnlyWhenComplete() = runBlocking {
        running()
        val pic = File(tmp.root, "Games/Karateka.jpg")
        assertTrue(screen.savePicture(pic.path))
        assertEquals("2x1", pic.readText())
        assertFalse("no temporary file left", File(pic.path + ".tmp").exists())
        failWrite = true
        assertFalse(screen.savePicture(pic.path))
        assertEquals("the old picture stays", "2x1", pic.readText())
    }

    @Test
    fun theTextScreenIsTheEnginesWhileItRuns() = runBlocking {
        val text = TextGrid(columns = 40, screenRows = 24, firstRow = 0, rows = listOf("LAMP"))
        rig.engine.textScreen = text
        assertNull("nothing running", screen.readText())
        running()
        assertSame(text, screen.readText())
    }
}
