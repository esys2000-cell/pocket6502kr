package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.JOYPAD_B
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.JOYPAD_DOWN
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.JOYPAD_LEFT
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.JOYPAD_RIGHT
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.JOYPAD_UP
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.STICK
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * vice-libretro on the PC: each direction and fire, alone and together,
 * reach joystick port 2 (up 1, down 2, left 4, right 8, fire 16, as the
 * program shows them).
 */
@Category(PcHostTest::class)
class ViceJoystickTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun theStickAndFireReachPortTwo() {
        vice.start(vice.write("joystick.prg", TestPrograms.program("JOYSTICK", Ending.Joystick)))

        vice.awaitScreen("JOY 0 ")
        hold(JOYPAD_B)
        vice.awaitScreen("JOY 16 ")
        hold(JOYPAD_UP, JOYPAD_RIGHT)
        vice.awaitScreen("JOY 9 ")
        hold(JOYPAD_DOWN, JOYPAD_LEFT, JOYPAD_B)
        vice.awaitScreen("JOY 22 ")
        hold()
        vice.awaitScreen("JOY 0 ")
    }

    private fun hold(vararg buttons: Int) = vice.process.joypad(STICK, buttons.fold(0) { bits, b -> bits or (1 shl b) })
}
