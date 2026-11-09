package com.rainbowdev.pocket.design

import androidx.compose.runtime.staticCompositionLocalOf
import com.rainbowdev.pocket.core.AppConfig

/** The app's [AppConfig], given to every screen by the activity. */
val LocalAppConfig = staticCompositionLocalOf<AppConfig> { error("no AppConfig provided") }
