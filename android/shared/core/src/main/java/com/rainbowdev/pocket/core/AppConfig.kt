package com.rainbowdev.pocket.core

import androidx.annotation.DrawableRes

/**
 * What the shared code needs to know about the app it's in. Built once by
 * the Application, the only place that reads `BuildConfig` (in a library
 * module, `BuildConfig` would be the library's, not the app's).
 */
class AppConfig(
    /** "POCKET6502": the ABOUT page's title. */
    val appName: String,
    val versionName: String,
    /** The online help's contents page; its pages are beside it, `<page>.html`. */
    val helpUrl: String,
    /** The ROMs come with the app (the bundled flavour): no ROMS screen. */
    val bundledRoms: Boolean,
    /** A shared profile file's type, and its name's extension (with the dot). */
    val profileMimeType: String,
    val profileExtension: String,
    /** The picture on the game screen before a machine starts: the app's artwork. */
    @DrawableRes val splash: Int,
    val about: AboutTexts
) {
    /** The section [anchor] on the help's [page] (docs/help/<page>.md). */
    fun helpSection(page: String, anchor: String): String = "$helpUrl$page.html#$anchor"
}

/** The ABOUT page's paragraphs that are the app's own statements, shown word for word. */
class AboutTexts(
    /** Under the title: what the app is. */
    val tagline: String,
    /** OPEN SOURCE LICENSES: the app's licence and the engines it incorporates. */
    val licence: String,
    /** SOURCE CODE: what's published, above the link to [sourceUrl]. */
    val source: String,
    val sourceUrl: String,
    val trademark: String,
    val disclaimer: String
)
