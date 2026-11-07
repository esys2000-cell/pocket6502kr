package com.pocket6502.core

import com.pocket6502.words.ScreenArea
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun theTextScreenKnowsWhereTheEngineShowsIt() = runBlocking {
        running()
        val raw = IntArray(2 + 24 * 40) { 0xA0 }
        raw[0] = 1
        raw[1] = 40
        "LAMP".forEachIndexed { x, c -> raw[2 + x] = c.code or 0x80 }
        rig.engine.textScreen = raw
        // The fake's engine shows the screen in the right half of its picture.
        rig.engine.screenArea = ScreenArea(0.5f, 0f, 1f, 1f)
        val text = screen.readText()!!
        assertNull("left half is border", text.wordAt(0.01f, 0.01f))
        assertEquals("lamp", text.wordAt(0.51f, 0.01f))
    }
}
