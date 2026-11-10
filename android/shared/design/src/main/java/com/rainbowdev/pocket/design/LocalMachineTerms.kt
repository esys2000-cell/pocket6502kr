package com.rainbowdev.pocket.design

import androidx.compose.runtime.staticCompositionLocalOf
import com.rainbowdev.pocket.core.MachineTerms

/**
 * How the shared texts name the machine chosen now ([com.rainbowdev.pocket.core.MachineModel.terms]),
 * given to every screen by the activity. Static: it changes only when the
 * machine chosen is named differently, and then every screen should follow.
 */
val LocalMachineTerms = staticCompositionLocalOf<MachineTerms> { error("no MachineTerms provided") }
