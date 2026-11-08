package com.pocket6502

import android.content.Context
import com.pocket6502.core.AppConfig

/** Pocket6502: the Apple II family, and the only reader of its BuildConfig. */
class Pocket6502Application : PocketApplication() {

    override val config = AppConfig(
        appName = "POCKET6502",
        versionName = BuildConfig.VERSION_NAME,
        helpUrl = "https://rainbowdev-studio.gitlab.io/pocket6502/help.html",
        bundledRoms = BuildConfig.BUNDLED_ROMS,
        // The same as the manifest's intent filters for opening a profile.
        profileMimeType = "application/vnd.pocket6502.profile+json",
        profileExtension = ".pocket6502profile"
    )

    override val hints = Pocket6502Hints.CATALOG

    override fun createFamily(context: Context) = AppleFamily.create(context)
}
