package com.pocket6502.disk

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

class DiskSlotManager(private val context: Context) {

    var currentDiskPath: String? = null
        private set
    var currentDisk2Path: String? = null
        private set
    var currentHdPath: String? = null
        private set

    private val loadedUris = mutableMapOf<Int, Uri>()

    fun lastLoadedUri(drive: Int): Uri? = loadedUris[drive]

    fun recordDisk(drive: Int, displayName: String) {
        val name = displayName.ifBlank { null }
        when (drive) {
            DRIVE_HD -> currentHdPath = name
            DRIVE_2 -> currentDisk2Path = name
            else -> currentDiskPath = name
        }
    }

    fun recordUri(drive: Int, uri: Uri) {
        loadedUris[drive] = uri
    }

    fun ejectDisk(drive: Int) {
        cachedDisk(drive)?.delete()
        when (drive) {
            DRIVE_HD -> currentHdPath = null
            DRIVE_2 -> currentDisk2Path = null
            else -> currentDiskPath = null
        }
        loadedUris.remove(drive)
    }

    fun cachedDisk(drive: Int): File? {
        val displayName: String?
        val prefix: String
        val defaultExtension: String
        when (drive) {
            DRIVE_HD -> {
                displayName = currentHdPath
                prefix = "_hd"
                defaultExtension = "hdv"
            }
            DRIVE_2 -> {
                displayName = currentDisk2Path
                prefix = "_d2"
                defaultExtension = "dsk"
            }
            else -> {
                displayName = currentDiskPath
                prefix = "_d1"
                defaultExtension = "dsk"
            }
        }
        val extension = displayName
            ?.substringAfterLast('.', defaultExtension)
            ?.lowercase()
            ?: return null
        return File(context.filesDir, "${prefix}_cache.$extension")
            .takeIf(File::exists)
    }

    fun cacheFileForDrive(drive: Int, fileName: String): File {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        val prefix = when (drive) {
            DRIVE_HD -> "_hd"
            DRIVE_2 -> "_d2"
            else -> "_d1"
        }
        return File(context.filesDir, "${prefix}_cache.$extension")
    }

    fun copyUriToCache(uri: Uri, drive: Int, fileName: String): File {
        val outFile = cacheFileForDrive(drive, fileName)
        val tmpFile = File(outFile.parent, outFile.name + ".tmp")
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                FileOutputStream(tmpFile).use { fos -> stream.copyTo(fos) }
            } ?: error("Could not open $fileName")
            if (!tmpFile.renameTo(outFile)) {
                tmpFile.inputStream().use { src ->
                    outFile.outputStream().use { dst -> src.copyTo(dst) }
                }
                tmpFile.delete()
            }
        } catch (e: Exception) {
            tmpFile.delete()
            throw e
        }
        return outFile
    }

    fun isSupportedExtension(fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in SUPPORTED_EXTENSIONS
    }

    fun isHardDiskExtension(fileName: String): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext in HD_EXTENSIONS
    }

    companion object {
        const val DRIVE_1 = 1
        const val DRIVE_2 = 2
        const val DRIVE_HD = 7

        val SUPPORTED_EXTENSIONS = setOf("dsk", "do", "po", "nib", "woz", "2mg", "hdv", "zip", "gz")
        val HD_EXTENSIONS = setOf("hdv")
    }
}
