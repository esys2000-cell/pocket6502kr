package com.pocket6502.roms

import com.pocket6502.core.RomChoice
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

/** The app's copies of [catalog]'s ROMs, imported from the user's ROM folder. */
class RomRepository(private val context: Context, private val catalog: RomCatalog) {
    val cacheDir: File get() = cacheDir(context)

    /** Every ROM's state. */
    fun statuses(): List<RomStatus> = catalog.statuses(cacheDir)

    /** [withMedia]: slot numbers ([RomCatalog.requiredFor]). */
    fun missingFor(modelId: Int, withMedia: Set<Int>, choice: RomChoice? = null): List<RomStatus> =
        catalog.missingFor(cacheDir, modelId, withMedia, choice)

    /**
     * Makes the ROM cache match the user's ROM folder. Never wipes ROMs it
     * can't replace: if the folder can't be read (e.g. the permission was
     * revoked or the storage is unmounted) or no longer contains a single ROM
     * file, this fails and the ROMs imported earlier are kept. A file that
     * can't be read keeps its earlier copy too. Only a readable folder that
     * no longer has a given ROM removes it.
     */
    suspend fun importFolder(uri: Uri): RomImportResult =
        withContext(Dispatchers.IO) {
            val root = DocumentFile.fromTreeUri(context, uri)
                ?: error("Could not open ROM folder")
            val listing = try {
                if (!root.exists() || !root.canRead()) null else root.listFiles()
            } catch (e: Exception) {
                null
            } ?: error("The ROM folder can't be read. Choose it again in ROMS.")
            val destination = cacheDir
            val imported = mutableListOf<String>()
            val issues = mutableListOf<RomImportIssue>()
            val documentsByName = listing
                .filter { runCatching { it.isFile }.getOrDefault(false) }
                .mapNotNull { document ->
                    catalog.find(document.name)?.let { spec -> spec to document }
                }
                .associateBy({ it.first.canonicalName }, { it.second })
            if (documentsByName.isEmpty() && catalog.specs.any { File(destination, it.canonicalName).exists() }) {
                throw RomFolderEmptyException()
            }

            catalog.specs.forEach { spec ->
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
                statuses = catalog.statuses(destination)
            )
        }

    companion object {
        /** No ROM is bigger than this (the IIgs ROM 03, 256 KB); a larger file isn't copied in full. */
        internal const val MAX_ROM_BYTES = 256L * 1024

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
    }
}

/** The ROM folder opened but has no ROM files; the earlier copies are kept. */
class RomFolderEmptyException :
    IllegalStateException("No ROM files found in the ROM folder. Keeping the ROMs imported earlier.")
