package com.pocket6502.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.pocket6502.roms.AppRomFolderStore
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
    /** The folder the user just picked stays readable after a restart (best effort: a refusal leaves it as it was). */
    fun keepReadable(folder: String)
    /**
     * Copies the ROMs in [folder] into the app's ROM folder; the ROM list
     * after. Throws when the folder can't be read (the earlier copies stay).
     */
    suspend fun importFolder(folder: String): List<RomStatus>
    /** Where the engine reads the copied ROMs. */
    val directory: String
}

/** [RomSource] and [RomFiles] on [RomRepository] and the app's settings. */
class AppRoms(
    private val context: Context,
    catalog: RomCatalog,
    private val folderStore: AppRomFolderStore,
    override val bundled: Boolean
) : RomSource, RomFiles {
    private val repository = RomRepository(context, catalog)
    override fun missingFor(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice?) =
        repository.missingFor(model, withMedia, choice)
    override fun statuses() = repository.statuses()

    override var folder: String?
        get() = folderStore.romFolderUri?.toString()
        set(value) { folderStore.romFolderUri = value?.let(Uri::parse) }
    override fun keepReadable(folder: String) {
        runCatching { context.contentResolver.takePersistableUriPermission(Uri.parse(folder), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }
    override suspend fun importFolder(folder: String) = repository.importFolder(Uri.parse(folder)).statuses
    override val directory: String get() = repository.cacheDir.absolutePath
}
