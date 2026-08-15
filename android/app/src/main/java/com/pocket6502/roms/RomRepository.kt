package com.pocket6502.roms

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

data class RomImportIssue(
    val name: String,
    val state: RomValidationState
)

data class RomImportResult(
    val imported: List<String>,
    val issues: List<RomImportIssue>,
    val statuses: List<RomStatus>
)

object RomRepository {
    private const val PREFERENCES = "rom_library"
    private const val ROM_FOLDER_URI = "rom_folder_uri"

    fun cacheDir(context: Context): File =
        File(context.filesDir, "roms").apply { mkdirs() }

    fun selectedFolder(context: Context): Uri? =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getString(ROM_FOLDER_URI, null)
            ?.let(Uri::parse)

    fun rememberFolder(context: Context, uri: Uri) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString(ROM_FOLDER_URI, uri.toString())
            .apply()
    }

    fun statuses(context: Context): List<RomStatus> =
        RomCatalog.statuses(cacheDir(context))

    fun missingFor(
        context: Context,
        modelId: Int,
        hardDisk: Boolean
    ): List<RomStatus> =
        RomCatalog.missingFor(cacheDir(context), modelId, hardDisk)

    suspend fun importFolder(context: Context, uri: Uri): RomImportResult =
        withContext(Dispatchers.IO) {
            val root = DocumentFile.fromTreeUri(context, uri)
                ?: error("Could not open ROM folder")
            val destination = cacheDir(context)
            val imported = mutableListOf<String>()
            val issues = mutableListOf<RomImportIssue>()
            val documentsByName = root.listFiles()
                .filter(DocumentFile::isFile)
                .mapNotNull { document ->
                    RomCatalog.find(document.name)?.let { spec -> spec to document }
                }
                .associateBy({ it.first.canonicalName }, { it.second })

            RomCatalog.specs.forEach { spec ->
                    val target = File(destination, spec.canonicalName)
                    val document = documentsByName[spec.canonicalName]
                    if (document == null) {
                        target.delete()
                        return@forEach
                    }
                    val temporary = File(destination, ".${spec.canonicalName}.import")
                    temporary.delete()

                    val stream = context.contentResolver.openInputStream(document.uri)
                    if (stream == null) {
                        target.delete()
                        issues += RomImportIssue(spec.canonicalName, RomValidationState.MISSING)
                        return@forEach
                    }
                    stream.use { input ->
                        temporary.outputStream().buffered().use { output ->
                            input.copyTo(output)
                        }
                    }

                    val state = RomCatalog.validate(temporary, spec)
                    if (state != RomValidationState.VALID) {
                        temporary.delete()
                        target.delete()
                        issues += RomImportIssue(spec.canonicalName, state)
                        return@forEach
                    }

                    Files.move(
                        temporary.toPath(),
                        target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING
                    )
                    imported += spec.canonicalName
                }

            RomImportResult(
                imported = imported,
                issues = issues,
                statuses = RomCatalog.statuses(destination)
            )
        }

    fun clear(context: Context) {
        cacheDir(context).listFiles()?.forEach(File::delete)
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .remove(ROM_FOLDER_URI)
            .apply()
    }
}
