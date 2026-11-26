package com.pocket6502

import com.pocket6502.asimov.AsimovSource
import com.rainbowdev.pocket.amiga.online.AmigaOnlineSource
import com.rainbowdev.pocket.atari.online.AtarimaniaSource
import com.rainbowdev.pocket.design.hints.PlacedHint
import com.rainbowdev.pocket.library.OnlineLibrary
import com.rainbowdev.pocket.online.OnlineBrowser
import com.rainbowdev.pocket.online.OnlineHints
import com.rainbowdev.pocket.online.OnlineHttp
import com.rainbowdev.pocket.roms.RomDownloads

/** What the online flavour adds: its online libraries, behind ONLINE LIBRARIES on every machine, and their hints. */
object OnlineFeature {
    val hints: List<PlacedHint> = OnlineHints.PLACED

    /**
     * Every request the libraries make names the app, its version and its
     * home, so the sites know who's asking (and nothing of the phone, which
     * Android's own default would say).
     */
    private val http = OnlineHttp("Pocket6502/${BuildConfig.VERSION_NAME} (+https://gitlab.com/rainbowdev-studio/pocket6502)")

    /** ROM SETUP's GET: a file from its makers' site, as the libraries fetch theirs. */
    val romDownloads: RomDownloads = OnlineRomDownloads(http)

    val libraries: List<OnlineLibrary> = listOf(
        OnlineBrowser(AsimovSource(http), http),
        OnlineBrowser(AtarimaniaSource.LIBRARY, http),
        OnlineBrowser(AmigaOnlineSource.LIBRARY, http)
    )
}
