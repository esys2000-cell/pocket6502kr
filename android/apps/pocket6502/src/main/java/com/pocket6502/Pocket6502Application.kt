package com.pocket6502

import android.content.Context
import com.pocket6502.core.settings.SettingsMigrationSteps
import com.rainbowdev.pocket.core.AboutTexts
import com.rainbowdev.pocket.core.AppConfig
import com.rainbowdev.pocket.ui.PocketApplication

/** Pocket6502: the Apple II family, and the only reader of its BuildConfig. */
class Pocket6502Application : PocketApplication() {

    override val config = AppConfig(
        appName = "POCKET6502",
        versionName = BuildConfig.VERSION_NAME,
        helpUrl = "https://rainbowdev-studio.gitlab.io/pocket6502/help.html",
        bundledRoms = BuildConfig.BUNDLED_ROMS,
        // The same as the manifest's intent filters for opening a profile.
        profileMimeType = "application/vnd.pocket6502.profile+json",
        profileExtension = ".pocket6502profile",
        splash = R.drawable.splash,
        about = AboutTexts(
            tagline = "Apple II emulator for Android",
            licence = "This application is licensed under the GNU General Public " +
                "License version 3 (GPLv3). It incorporates modified AppleWin " +
                "emulation software (GPL version 2 or later) and KEGS, the " +
                "Apple IIgs emulator by Kent Dickey (GPLv3). You may redistribute " +
                "and/or modify it under the terms of the GPL as published by the " +
                "Free Software Foundation.",
            source = "The complete source code for this application, and the exact " +
                "AppleWin and KEGS versions it is built from, is available at:",
            sourceUrl = "https://gitlab.com/rainbowdev-studio/pocket6502#source-code",
            trademark = "Pocket6502 is an independent project and is not affiliated with, " +
                "endorsed by, or sponsored by Apple Inc. Apple and Apple II are " +
                "trademarks of Apple Inc.",
            disclaimer = "Pocket6502 is an emulation engine only and does not include any " +
                "copyrighted software. Users are solely responsible for ensuring " +
                "that any software they load or download complies with applicable " +
                "copyright laws in their jurisdiction. The developers do not condone " +
                "or encourage piracy."
        )
    )

    override val featureHints = AsimovFeature.hints

    override val onlineLibrary = AsimovFeature.library

    override val settingsSteps = SettingsMigrationSteps.ALL

    override fun createFamilies(context: Context) = listOf(AppleFamily.create(context))
}
