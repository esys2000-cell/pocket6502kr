package com.pocket6502.core

import android.content.Context
import android.net.Uri
import com.pocket6502.BuildConfig
import com.pocket6502.core.settings.PreferencesManager
import com.pocket6502.roms.RomChoice
import com.pocket6502.roms.RomCatalog
import com.pocket6502.roms.RomRepository
import com.pocket6502.roms.RomStatus

/**
 * The user's ROM folder and the app's copies of its ROMs
 * ([AppRoms] in the app; a fake in tests).
 */
interface RomFiles {
    /** The ROM folder the user chose (a document tree URI), kept; null if none. */
    var folder: String?
    /**
     * Copies the ROMs in [folder] into the app's ROM folder; the ROM list
     * after. Throws when the folder can't be read (the earlier copies stay).
     */
    suspend fun importFolder(folder: String): List<RomStatus>
    /** Where the engine reads the copied ROMs. */
    val directory: String
}

/** [RomSource] and [RomFiles] on [RomRepository] and the app's settings. */
class AppRoms(context: Context, catalog: RomCatalog, private val prefs: PreferencesManager) : RomSource, RomFiles {
    private val repository = RomRepository(context, catalog)
    override val bundled = BuildConfig.BUNDLED_ROMS
    override fun missingFor(modelId: Int, withMedia: Set<SlotId>, choice: RomChoice?) =
        repository.missingFor(modelId, withMedia.numbers(), choice)
    override fun statuses() = repository.statuses()

    override var folder: String?
        get() = prefs.romFolderUri?.toString()
        set(value) { prefs.romFolderUri = value?.let(Uri::parse) }
    override suspend fun importFolder(folder: String) = repository.importFolder(Uri.parse(folder)).statuses
    override val directory: String get() = repository.cacheDir.absolutePath
}
