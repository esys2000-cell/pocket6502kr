package com.rainbowdev.pocket.roms

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.SlotId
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
    fun missingFor(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice? = null): List<RomStatus> =
        catalog.missingFor(cacheDir, model, withMedia, choice)

    /**
     * Makes the ROM cache match the user's ROM folder and its subfolders
     * ([RomCatalog.findIn]). Never wipes ROMs it can't replace: if the
     * folder can't be read (e.g. the permission was revoked or the storage is
     * unmounted) or no longer contains a single ROM file, this fails and the
     * ROMs imported earlier are kept. A file that can't be read keeps its
     * earlier copy too, as does a ROM not found while a subfolder couldn't
     * be read. Only folders read whole that no longer have a given ROM
     * remove it.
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
            val search = catalog.findIn(listing.map { DocumentEntry(it, context.contentResolver) }, scratch = destination)
            val documentsByName = search.found.mapValues { it.value.document }
            if (documentsByName.isEmpty() && catalog.specs.any { File(destination, it.canonicalName).exists() }) {
                throw RomFolderEmptyException()
            }

            catalog.specs.forEach { spec ->
                    val target = File(destination, spec.canonicalName)
                    val document = documentsByName[spec.canonicalName]
                    if (document == null) {
                        if (search.complete) target.delete()
                        return@forEach
                    }
                    val temporary = File(destination, ".${spec.canonicalName}.import")
                    temporary.delete()

                    var tooLarge = false
                    val copied = try {
                        val stream = context.contentResolver.openInputStream(document.uri)
                        stream?.use { input ->
                            temporary.outputStream().buffered().use { output ->
                                tooLarge = !copyAtMost(input, output, spec.largestSize)
                            }
                        } != null
                    } catch (e: Exception) {
                        false
                    }
                    if (tooLarge) {
                        // Bigger than this ROM is, so it can't be it: stopped copying.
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

    /**
     * Saves [file] in the ROM folder [uri] as [name], in place of a file of
     * that name: written beside it first, so a failed copy leaves the old one.
     */
    suspend fun save(uri: Uri, name: String, file: File) = withContext(Dispatchers.IO) {
        val folder = DocumentFile.fromTreeUri(context, uri) ?: error("Could not open the ROM folder")
        val partial = folder.findFile("$name.part")?.also { it.delete() }
            ?: folder.createFile("application/octet-stream", "$name.part")
            ?: error("The ROM folder can't be written to. Choose it again in ROMS.")
        val written = checkNotNull(context.contentResolver.openOutputStream(partial.uri, "w")) { "The ROM folder can't be written to." }
        written.use { out -> file.inputStream().use { it.copyTo(out) } }
        folder.findFile(name)?.delete()
        if (!partial.renameTo(name)) {
            partial.delete()
            error("$name couldn't be saved in the ROM folder.")
        }
    }

    companion object {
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

/** A [DocumentFile] as the ROM search reads it: one that can't be asked about is neither a file nor readable. */
private class DocumentEntry(val document: DocumentFile, private val resolver: ContentResolver) : RomFolderEntry<DocumentEntry> {
    override val name: String? get() = document.name
    override val isFile: Boolean get() = runCatching { document.isFile }.getOrDefault(false)
    /** The provider's size; it says 0 when it doesn't know, which is taken as not knowing (an empty file is no ROM either way). */
    override val size: Long? get() = runCatching { document.length() }.getOrNull()?.takeIf { it > 0 }
    override fun sha256(): String? = runCatching { resolver.openInputStream(document.uri)?.use { RomCatalog.sha256(it) } }.getOrNull()
    override fun copyTo(target: File, maxBytes: Long): RomCopy = runCatching {
        resolver.openInputStream(document.uri)?.use { input -> target.outputStream().use { RomRepository.copyAtMost(input, it, maxBytes) } }
    }.getOrNull().let { whole ->
        when (whole) {
            true -> RomCopy.COPIED
            false -> RomCopy.TOO_BIG
            null -> RomCopy.UNREADABLE
        }
    }
    override fun entries(): List<DocumentEntry>? =
        runCatching { document.listFiles().map { DocumentEntry(it, resolver) } }.getOrNull()
}

/** The ROM folder opened but has no ROM files; the earlier copies are kept. */
class RomFolderEmptyException :
    IllegalStateException("No ROM files found in the ROM folder. Keeping the ROMs imported earlier.")
