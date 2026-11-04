package com.pocket6502.core

import java.util.Locale
import kotlin.math.roundToInt

/** [MachineSpeeds.STOCK_PERCENT]; here so the entries can use it (their companion isn't set up yet). */
private const val STOCK = 100

/**
 * The speeds a machine offers in SYS → SPEED: its choices, how they're
 * shown, and the setting that keeps the user's pick. Every speed is a
 * percent of the machine's own stock speed, so [STOCK_PERCENT] is normal on
 * each; the engine turns it into its clock (AppleWin: a multiplier; KEGS:
 * its 1 MHz, 2.8 MHz and accelerator speeds, kegs_machine_set_speed).
 *
 * Each machine keeps its own pick ([settingKey]): 3X on the IIe doesn't
 * start the IIgs fast, nor 1 MHz on the IIgs the IIe slow.
 */
enum class MachineSpeeds(
    /** The choices, slowest first; any the engine can't run are left out at run time. */
    val presets: List<Int>,
    /** Where the pick is kept (PreferencesManager). */
    val settingKey: String
) {
    /** II, II Plus, IIe (AppleWin): multiples of the 1 MHz 6502. */
    APPLE_II(listOf(50, 100, 200, 300), "speed_percent") {
        override fun label(percent: Int): String {
            val times = percent / 100f
            return if (times == times.toLong().toFloat()) "${times.toLong()}X"
            else "${String.format(Locale.US, "%.1f", times)}X"
        }
    },

    /**
     * IIgs (KEGS): the real machine's speeds, not multiples. 1 MHz (its
     * slow speed), 2.8 MHz (stock) and 8 MHz (an accelerator card, as the
     * ZipGS or TransWarp GS); IIGS_DESIGN.md section 11.
     */
    APPLE_IIGS(listOf(37, STOCK, 286), "speed_percent_iigs") {
        override fun label(percent: Int): String {
            val mhz = (IIGS_STOCK_MHZ * percent / 100 * 10).roundToInt() / 10f
            val shown = if (mhz == mhz.toLong().toFloat()) mhz.toLong().toString()
                else String.format(Locale.US, "%.1f", mhz)
            return "$shown MHz"
        }
    };

    /** How [percent] is shown in the menu and on the toolbar badge ("2X", "8 MHz"). */
    abstract fun label(percent: Int): String

    /** [stored] if it's one of the [presets], else normal speed. */
    fun validOrStock(stored: Int): Int = if (stored in presets) stored else STOCK_PERCENT

    companion object {
        /** Normal speed on every machine; the badge shows any other. */
        const val STOCK_PERCENT = STOCK

        /** A stock IIgs's fast speed: what [APPLE_IIGS]'s percents are of. */
        const val IIGS_STOCK_MHZ = 2.8f
    }
}
