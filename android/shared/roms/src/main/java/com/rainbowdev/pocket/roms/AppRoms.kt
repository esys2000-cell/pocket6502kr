package com.rainbowdev.pocket.roms

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.SlotId
import java.io.File

/**
 * The user's ROM folder and the app's copies of its ROMs
 * ([AppRoms] in the app; a fake in tests).
 */
interface RomFiles {
    /** The ROM folder the user chose (a document tree URI), kept; null if none. */
    var folder: String?
    /**
     * The folder the user just picked stays readable after a restart, and
     * writable, so ROM SETUP can save a download there (best effort: a
     * refusal leaves it as it was).
     */
    fun keep(folder: String)
    /** The app may save files in [folder] (kept writable: picked since it asked for that). */
    fun canSave(folder: String): Boolean
    /** Saves [file] in [folder] as [name], replacing a file of that name. Throws when it can't. */
    suspend fun save(folder: String, name: String, file: File)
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
    override fun keep(folder: String) {
        val uri = Uri.parse(folder)
        val resolver = context.contentResolver
        runCatching { resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            .onFailure { runCatching { resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
    }
    override fun canSave(folder: String): Boolean =
        context.contentResolver.persistedUriPermissions.any { it.uri.toString() == folder && it.isWritePermission }
    override suspend fun save(folder: String, name: String, file: File) = repository.save(Uri.parse(folder), name, file)
    override suspend fun importFolder(folder: String) = repository.importFolder(Uri.parse(folder)).statuses
    override val directory: String get() = repository.cacheDir.absolutePath
}
