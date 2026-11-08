package com.pocket6502.core

/**
 * What the shared code needs to know about the app it's in. Built once by
 * the Application, the only place that reads `BuildConfig` (in a library
 * module, `BuildConfig` would be the library's, not the app's).
 */
class AppConfig(
    /** "POCKET6502": the ABOUT page's title. */
    val appName: String,
    val versionName: String,
    /** The online help; its sections are anchors in it. */
    val helpUrl: String,
    /** The ROMs come with the app (the bundled flavour): no ROMS screen. */
    val bundledRoms: Boolean,
    /** A shared profile file's type, and its name's extension (with the dot). */
    val profileMimeType: String,
    val profileExtension: String
) {
    /** The help's section [anchor]. */
    fun helpSection(anchor: String): String = "$helpUrl#$anchor"
}
