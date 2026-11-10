package com.rainbowdev.pocket.core

/**
 * Settings values several modules share. A value one module uses is kept
 * there. The speeds are not here: each machine's are in MachineSpeeds, and
 * the engines own their limits (MachineController.speedLimits).
 */
object PocketConstants {
    const val DEFAULT_VOLUME_PERCENT = 50
    /** Every 0–100 % setting: volumes, haptic strength, shader sliders. */
    val PERCENT_RANGE = 0..100
}
