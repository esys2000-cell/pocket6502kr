package com.rainbowdev.pocket.ui

import android.content.Context
import com.rainbowdev.pocket.controls.AppControlsStore
import com.rainbowdev.pocket.core.settings.AppMachineSettingsStore
import com.rainbowdev.pocket.core.settings.FamilySettings
import com.rainbowdev.pocket.design.hints.AppHintStore
import com.rainbowdev.pocket.input.AppHapticsStore
import com.rainbowdev.pocket.input.AppInputStore
import com.rainbowdev.pocket.media.AppDiskFolderStore
import com.rainbowdev.pocket.roms.AppRomFolderStore
import com.rainbowdev.pocket.saves.AppSessionSetting
import com.rainbowdev.pocket.words.AppWordListsStore

/**
 * Every user setting the app saves, by the module that owns it: each store
 * keeps its own keys and lists them ([com.rainbowdev.pocket.core.settings.SettingsFiles]).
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
