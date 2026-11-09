package com.pocket6502.ui

import android.content.Context
import com.pocket6502.core.AppHapticsStore
import com.pocket6502.core.AppSessionSetting
import com.pocket6502.core.settings.AppMachineSettingsStore
import com.pocket6502.core.settings.FamilySettings
import com.pocket6502.custominput.AppControlsStore
import com.pocket6502.disk.AppDiskFolderStore
import com.pocket6502.hints.AppHintStore
import com.pocket6502.input.AppInputStore
import com.pocket6502.roms.AppRomFolderStore
import com.pocket6502.words.AppWordListsStore

/**
 * Every user setting the app saves, by the module that owns it: each store
 * keeps its own keys and lists them ([com.pocket6502.core.settings.SettingsFiles]).
 * Not here: a family's own settings, kept by its owners (for Pocket6502,
 * the IIgs System disk in [com.pocket6502.core.AppSystemDiskStore]).
 */
class AppSettings(context: Context, family: FamilySettings) {
    /** Model, video mode, border, speeds and sound. */
    val machine = AppMachineSettingsStore(context, family)

    /** VIEW → SHADER and the picture's size. */
    val view = AppViewStore(context)

    /** The input in use and the full keyboard's opacity. */
    val input = AppInputStore(context)

    val haptics = AppHapticsStore(context)

    /** Custom profiles in use, and the controllers asked about. */
    val controls = AppControlsStore(context)

    val wordLists = AppWordListsStore(context)

    val hints = AppHintStore(context)

    /** GAME → AUTOSAVE SESSION. */
    val session = AppSessionSetting(context)

    val diskFolder = AppDiskFolderStore(context)

    val romFolder = AppRomFolderStore(context)
}
