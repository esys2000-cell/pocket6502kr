package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.core.Modifiers
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * vice-libretro on the PC with [C64Keyboard]'s SHIFT LOCK, latched as the
 * app's locking keys are: down until pressed again. It's left SHIFT to the
 * C64, and the host counts a key's holders (`strokes.c`), so SHIFT pressed
 * and let go meanwhile doesn't let it up.
 */
@Category(PcHostTest::class)
class ViceShiftLockTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun shiftLockHoldsShiftThroughShiftsOwnPressUntilItComesUp() {
        vice.start(vice.write("ready.prg", TestPrograms.program("KEYBOARD", Ending.Ready)))
        // The program's own line: BASIC's start-up screen says READY. too, before the program loads.
        vice.awaitScreen("READY FOR INPUT")

        vice.process.key(key("SHIFT_LOCK"), true)
        vice.awaitC64Time(KEY_SECONDS)
        vice.press(key("1"))
        vice.holding(key("LSHIFT")) { vice.press(key("2")) }
        vice.press(key("3"))
        vice.process.key(key("SHIFT_LOCK"), false)
        vice.awaitC64Time(KEY_SECONDS)
        vice.press(key("4"))
        vice.awaitScreen("!\"#4")
    }

    private fun key(action: String) = checkNotNull(C64Keyboard.encode(action, Modifiers.NONE)) { "the C64 has $action" }

    private companion object {
        /** Down, or up, a few of the KERNAL's keyboard scans before the next key, as [ViceOnPc.holding]'s modifier is. */
        const val KEY_SECONDS = 0.1
    }
}
