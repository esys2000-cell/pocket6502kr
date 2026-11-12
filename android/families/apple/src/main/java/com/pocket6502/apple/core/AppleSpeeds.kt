package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.MachineSpeeds
import java.util.Locale
import kotlin.math.roundToInt

/** The Apple machines' [MachineSpeeds]. */
object AppleSpeeds {
    /** A stock IIgs's fast speed: what [IIGS]'s percents are of. */
    const val IIGS_STOCK_MHZ = 2.8f

    /** II, II Plus, IIe (AppleWin): multiples of the 1 MHz 6502. */
    val II = MachineSpeeds(listOf(50, 100, 200, 300), "speed_percent") { percent ->
        val times = percent / 100f
        if (times == times.toLong().toFloat()) "${times.toLong()}X"
        else "${String.format(Locale.US, "%.1f", times)}X"
    }

    /**
     * IIgs (KEGS): the real machine's speeds, not multiples. 1 MHz (its
     * slow speed), 2.8 MHz (stock) and 8 MHz (an accelerator card, as the
     * ZipGS or TransWarp GS); IIGS_DESIGN.md section 11.
     */
    val IIGS = MachineSpeeds(listOf(37, MachineSpeeds.STOCK_PERCENT, 286), "speed_percent_iigs") { percent ->
        val mhz = (IIGS_STOCK_MHZ * percent / 100 * 10).roundToInt() / 10f
        val shown = if (mhz == mhz.toLong().toFloat()) mhz.toLong().toString()
            else String.format(Locale.US, "%.1f", mhz)
        "$shown MHz"
    }

    val ALL = listOf(II, IIGS)
}
