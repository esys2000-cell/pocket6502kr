package com.rainbowdev.pocket.core

/**
 * The speeds a machine offers in SYS → SPEED: its choices, how they're
 * shown, and the setting that keeps the user's pick. Every speed is a
 * percent of the machine's own stock speed, so [STOCK_PERCENT] is normal on
 * each; the engine turns it into its clock (AppleWin: a multiplier; KEGS:
 * its 1 MHz, 2.8 MHz and accelerator speeds, kegs_machine_set_speed).
 *
 * Each machine keeps its own pick ([settingKey]): 3X on the IIe doesn't
 * start the IIgs fast, nor 1 MHz on the IIgs the IIe slow. The Apple
 * machines' are `AppleSpeeds`.
 */
class MachineSpeeds(
    /** The choices, slowest first; any the engine can't run are left out at run time. */
    val presets: List<Int>,
    /** Where the pick is kept ([com.rainbowdev.pocket.core.settings.AppMachineSettingsStore]). */
    val settingKey: String,
    /** How a percent is shown in the menu and on the toolbar badge ("2X", "8 MHz"). */
    private val labelOf: (percent: Int) -> String
) {
    fun label(percent: Int): String = labelOf(percent)

    /** [stored] if it's one of the [presets], else normal speed. */
    fun validOrStock(stored: Int): Int = if (stored in presets) stored else STOCK_PERCENT

    companion object {
        /** Normal speed on every machine; the badge shows any other. */
        const val STOCK_PERCENT = 100

        /** [percent] as a multiple of the machine's own clock: "0.5X", "1X", "2X". */
        fun multiple(percent: Int): String {
            val times = percent / STOCK_PERCENT.toFloat()
            return if (times == times.toLong().toFloat()) "${times.toLong()}X" else "${times}X"
        }
    }
}
