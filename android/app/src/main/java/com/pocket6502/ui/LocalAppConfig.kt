package com.pocket6502.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.pocket6502.core.AppConfig

/** The app's [AppConfig], given to every screen by the activity. */
val LocalAppConfig = staticCompositionLocalOf<AppConfig> { error("no AppConfig provided") }
