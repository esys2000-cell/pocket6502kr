package com.pocket6502

import android.content.Context
import com.pocket6502.core.settings.SettingsMigrationSteps
import com.rainbowdev.pocket.core.AboutTexts
import com.rainbowdev.pocket.core.AppConfig
import com.rainbowdev.pocket.libretro.AppProcessLauncher
import com.rainbowdev.pocket.libretro.EngineProcesses
import com.rainbowdev.pocket.ui.PocketApplication

/** Pocket6502: the Apple II, Commodore and Atari families, and the only reader of its BuildConfig. */
class Pocket6502Application : PocketApplication() {

    override val config = AppConfig(
        appName = "POCKET6502",
        versionName = BuildConfig.VERSION_NAME,
        helpUrl = "https://rainbowdev-studio.gitlab.io/pocket6502/help/",
        bundledRoms = BuildConfig.BUNDLED_ROMS,
        // The same as the manifest's intent filters for opening a profile.
        profileMimeType = "application/vnd.pocket6502.profile+json",
        profileExtension = ".pocket6502profile",
        splash = R.drawable.splash,
        about = AboutTexts(
            tagline = "Apple II, Commodore 64, Atari 8-bit and Amiga emulator for Android",
            licence = "This application is licensed under the GNU General Public " +
                "License version 3 (GPLv3). It incorporates modified AppleWin " +
                "emulation software (GPL version 2 or later), modified KEGS, the " +
                "Apple IIgs emulator by Kent Dickey (GPLv3), and modified VICE, the " +
                "Versatile Commodore Emulator, through its libretro port " +
                "vice-libretro (GPL version 2 or later), and modified atari800, " +
                "the Atari 800 emulator, through its libretro port " +
                "libretro-atari800 (GPL version 2 or later), with AltirraOS and " +
                "Altirra BASIC, Copyright (C) 2008-2018 Avery Lee, under an " +
                "all-permissive licence, and modified PUAE, the UAE Amiga " +
                "emulator, through its libretro port libretro-uae (GPL, any " +
                "version). You may redistribute " +
                "and/or modify it under the terms of the GPL as published by the " +
                "Free Software Foundation. It also includes the libretro API " +
                "header (libretro.h), Copyright (C) 2010-2024 The RetroArch team, " +
                "under the MIT licence.",
            source = "The complete source code for this application, and the exact " +
                "AppleWin, KEGS, VICE, atari800 and PUAE versions it is built from, is available at:",
            sourceUrl = "https://gitlab.com/rainbowdev-studio/pocket6502#source-code",
            trademark = "Pocket6502 is an independent project and is not affiliated with, " +
                "endorsed by, or sponsored by Apple Inc. or the owners of the " +
                "Commodore, Atari or Amiga trademarks. Apple and Apple II are trademarks of " +
                "Apple Inc. Commodore and Commodore 64, Atari, and Amiga are trademarks of " +
                "their respective owners.",
            disclaimer = "Pocket6502 is an emulation engine. It includes none of the " +
                "original machines' software" +
                (if (BuildConfig.BUNDLED_ROMS) ", except the Apple II ROMs that come with AppleWin" else "") +
                ", and no games. The Atari 8-bit runs on AltirraOS and Altirra BASIC, " +
                "free replacements for its own. The names the library gives Atari 8-bit " +
                "games come from Atarimania (atarimania.com), and the Amiga's from WHDownload " +
                "(whdownload.com) and Amiga 500 Archive (amiga500archive.com). The Amiga's WHDLoad games use " +
                "WHDLoad, Copyright (C) Bert Jahn, and SKick's Kickstart tables from Aminet, which the player gets " +
                "from their own sites (GET in SYS → ROMS); neither comes with the app. Users are solely responsible for ensuring " +
                "that any software they load or download complies with applicable " +
                "copyright laws in their jurisdiction. The developers do not condone " +
                "or encourage piracy."
        )
    )

    override val featureHints = OnlineFeature.hints

    override val onlineLibraries = OnlineFeature.libraries

    override val romDownloads = OnlineFeature.romDownloads

    override val settingsSteps = SettingsMigrationSteps.ALL

    override fun createFamilies(context: Context) =
        Pocket6502Families.create(context.filesDir, EngineProcesses(AppProcessLauncher(context)))
}
