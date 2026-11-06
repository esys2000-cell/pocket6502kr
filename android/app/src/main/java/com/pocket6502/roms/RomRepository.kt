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
    /** No ROM is bigger than this (the IIgs ROM 03, 256 KB); a larger file isn't copied in full. */
    internal const val MAX_ROM_BYTES = 256L * 1024

    /** The IIgs is in debug builds only for now (IIGS_DESIGN.md section 10): its ROMs too. */
    private val showIigsRoms = com.pocket6502.BuildConfig.DEBUG

    /** Copies up to [maxBytes]; false (stopping early) if [input] has more. */
    internal fun copyAtMost(input: java.io.InputStream, output: java.io.OutputStream, maxBytes: Long): Boolean {
        val buffer = ByteArray(8 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return true
            total += read
            if (total > maxBytes) return false
            output.write(buffer, 0, read)
        }
    }

    fun cacheDir(context: Context): File =
        File(context.filesDir, "roms").apply { mkdirs() }

    fun statuses(context: Context): List<RomStatus> =
        RomCatalog.statuses(cacheDir(context), includeIigs = showIigsRoms)

    fun missingFor(
        context: Context,
        modelId: Int,
        hardDisk: Boolean,
        iigsRom: IigsRom? = null
    ): List<RomStatus> =
        RomCatalog.missingFor(cacheDir(context), modelId, hardDisk, iigsRom)

    /**
     * Makes the ROM cache match the user's ROM folder. Never wipes ROMs it
     * can't replace: if the folder can't be read (e.g. the permission was
     * revoked or the storage is unmounted) or no longer contains a single ROM
     * file, this fails and the ROMs imported earlier are kept. A file that
     * can't be read keeps its earlier copy too. Only a readable folder that
     * no longer has a given ROM removes it.
     */
    suspend fun importFolder(context: Context, uri: Uri): RomImportResult =
        withContext(Dispatchers.IO) {
            val root = DocumentFile.fromTreeUri(context, uri)
                ?: error("Could not open ROM folder")
            val listing = try {
                if (!root.exists() || !root.canRead()) null else root.listFiles()
            } catch (e: Exception) {
                null
            } ?: error("The ROM folder can't be read. Choose it again in ROMS.")
            val destination = cacheDir(context)
            val imported = mutableListOf<String>()
            val issues = mutableListOf<RomImportIssue>()
            val documentsByName = listing
                .filter { runCatching { it.isFile }.getOrDefault(false) }
                .mapNotNull { document ->
                    RomCatalog.find(document.name)?.let { spec -> spec to document }
                }
                .associateBy({ it.first.canonicalName }, { it.second })
            if (documentsByName.isEmpty() && RomCatalog.specs.any { File(destination, it.canonicalName).exists() }) {
                throw RomFolderEmptyException()
            }

            RomCatalog.specs.forEach { spec ->
                    val target = File(destination, spec.canonicalName)
                    val document = documentsByName[spec.canonicalName]
                    if (document == null) {
                        target.delete()
                        return@forEach
                    }
                    val temporary = File(destination, ".${spec.canonicalName}.import")
                    temporary.delete()

                    var tooLarge = false
                    val copied = try {
                        val stream = context.contentResolver.openInputStream(document.uri)
                        stream?.use { input ->
                            temporary.outputStream().buffered().use { output ->
                                tooLarge = !copyAtMost(input, output, MAX_ROM_BYTES)
                            }
                        } != null
                    } catch (e: Exception) {
                        false
                    }
                    if (tooLarge) {
                        // Can't be this ROM (they're all 64 KB or less): stopped copying.
                        temporary.delete()
                        target.delete()
                        issues += RomImportIssue(spec.canonicalName, RomValidationState.INVALID_SIZE)
                        return@forEach
                    }
                    if (!copied) {
                        // Couldn't read it: keep the copy imported earlier, if any.
                        temporary.delete()
                        if (!target.exists()) {
                            issues += RomImportIssue(spec.canonicalName, RomValidationState.MISSING)
                        }
                        return@forEach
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
                statuses = RomCatalog.statuses(destination, includeIigs = showIigsRoms)
            )
        }
}

/** The ROM folder opened but has no ROM files; the earlier copies are kept. */
class RomFolderEmptyException :
    IllegalStateException("No ROM files found in the ROM folder. Keeping the ROMs imported earlier.")
