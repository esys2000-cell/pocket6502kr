package com.pocket6502.check

import com.pocket6502.core.AppleModel
import com.pocket6502.core.AppleSlots
import com.pocket6502.core.SaveStateResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pocket6502.ui.components.DiskStatusCodes
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * What every engine must do, on the phone with the real native code (see
 * tools/check.bat). Each test boots [model] to BASIC ([PromptDisk]) and
 * checks one thing by what the machine itself shows: BASIC prints the
 * answer, the text screen is read back. A model whose ROMs aren't on the
 * phone is skipped.
 */
@RunWith(AndroidJUnit4::class)
abstract class EngineCheck(private val model: AppleModel) {

    protected lateinit var machine: CheckMachine

    @Before
    fun boot() {
        machine = CheckMachine()
        machine.bootToPrompt(model)
    }

    @After
    fun shutDown() = machine.close()

    @Test
    fun drawsFramesAtItsFrameSize() {
        val size = machine.frameSize()
        val frame = machine.copyFrame(size)
        assertEquals("copyFrame's answer for ${size.width}x${size.height}", frame.expected, frame.answer)
        val first = frame.bitmap.getPixel(0, 0)
        val drawn = (0 until size.height step 4).any { y -> (0 until size.width step 4).any { x -> frame.bitmap.getPixel(x, y) != first } }
        assertTrue("the frame is one colour", drawn)
    }

    @Test
    fun keysReachTheMachine() = machine.printAndExpect("6*7", "42")

    @Test
    fun pasteReachesTheMachine() {
        machine.paste("PRINT 7*8")
        machine.waitForScreen("\"56\" from the paste") { CheckMachine.screenHasLine(it, "56") }
    }

    @Test
    fun machineButtonsReachTheMachine() {
        val buttons = required(machine.capabilities.machineButtons, "machine buttons")
        buttons.set(1)
        machine.printAndExpect("PEEK(49249) > 127", "1")
        buttons.set(0)
        machine.home()
        machine.printAndExpect("PEEK(49249) > 127", "0")
    }

    @Test
    fun joystickReachesTheMachine() {
        val stick = required(machine.capabilities.analogueJoystick, "joystick")
        stick.setAxes(1f, 1f)
        machine.printAndExpect("PDL(0) > 200", "1")
        stick.setAxes(-1f, -1f)
        machine.home()
        machine.printAndExpect("PDL(0) < 50", "1")
        machine.onEngine { releaseAllInput() }
    }

    @Test
    fun drivesInsertProtectAndEject() {
        val lights = required(machine.capabilities.mediaActivity, "drive lights")
        val protect = required(machine.capabilities.writeProtect, "write protect")
        fun snapshot() = required(lights.snapshot(), "drive lights while running")
        assertNotEquals("D1 has the boot disk", DiskStatusCodes.EMPTY, snapshot()[0])
        assertEquals("D2 starts empty", DiskStatusCodes.EMPTY, snapshot()[1])

        val blank = PromptDisk.write(File(machine.workDir, "blank.dsk"))
        assertEquals("insert D2: ${machine.onEngine { lastError() }}", 0, machine.onEngine { insert(AppleSlots.D2.id, blank.absolutePath) })
        assertNotEquals("D2 after insert", DiskStatusCodes.EMPTY, snapshot()[1])

        assertEquals("protect D2", 0, protect.set(AppleSlots.D2.id, true))
        assertEquals("D2 shown protected", 1, snapshot()[D2_PROTECTED])
        assertEquals("unprotect D2", 0, protect.set(AppleSlots.D2.id, false))
        assertEquals("D2 shown unprotected", 0, snapshot()[D2_PROTECTED])

        assertEquals("eject D2", 0, machine.onEngine { eject(AppleSlots.D2.id) })
        assertEquals("D2 after eject", DiskStatusCodes.EMPTY, snapshot()[1])
        assertTrue("protecting an empty drive is refused", protect.set(AppleSlots.D2.id, true) < 0)
    }

    @Test
    fun saveStateLoadsBackWhatWasOnScreen() {
        machine.printAndExpect("111*3", "333")
        val file = File(machine.workDir, "check.state")
        val saved = machine.onEngine { saveState(file.absolutePath) }
        assertEquals("save state: ${machine.onEngine { lastError() }}", SaveStateResult.OK, saved)
        assertTrue("no save state file", file.length() > 0)
        machine.home()
        val loaded = machine.onEngine { loadState(file.absolutePath) }
        assertEquals("load state: ${machine.onEngine { lastError() }}", SaveStateResult.OK, loaded)
        machine.waitForScreen("\"333\" back after loading") { CheckMachine.screenHasLine(it, "333") }
    }

    @Test
    fun takesEverySpeedItOffers() {
        val limits = machine.controller.speedLimits(model)
        for (percent in listOf(limits.first, limits.last, 100)) {
            assertTrue("speed $percent% refused", machine.onEngine { setSpeedPercent(percent) } >= 0)
        }
        machine.printAndExpect("2+2", "4")
    }

    @Test
    fun takesItsVolumes() {
        assertTrue("volume refused", machine.onEngine { setVolume(50) } >= 0)
        machine.capabilities.soundCard?.let { assertTrue("sound card volume refused", it.setVolume(50) >= 0) }
        machine.onEngine { setAudioMuted(true) }
        machine.printAndExpect("3+3", "6")
    }

    @Test
    fun resetLeavesAWorkingMachine() {
        machine.printAndExpect("4*4", "16")
        runBlocking { machine.controller.warmReset() }
        if (machine.controller.resetStartsDisks) {
            // A reset that starts the disks boots PromptDisk again, which clears the screen.
            machine.waitForScreen("the disk booted again", CheckMachine.BOOT_MS) {
                PromptDisk.atPrompt(it) && !CheckMachine.screenHasLine(it, "16")
            }
        } else {
            machine.waitForScreen("the prompt after Ctrl-Reset", CheckMachine.BOOT_MS, PromptDisk::atPrompt)
        }
        machine.printAndExpect("2+3", "5")
    }

    protected fun <T : Any> required(value: T?, what: String): T =
        value ?: throw AssertionError("${model.label} has no $what")

    private companion object {
        /** [com.pocket6502.core.MediaActivity.snapshot]'s D2 protected (0/1). */
        const val D2_PROTECTED = 5
    }
}
