package com.rainbowdev.pocket.media

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.OutputStream

/** [DiskFolder] over a folder the user picked with the system file picker. */
class DocumentDiskFolder private constructor(
    private val context: Context,
    private val dir: DocumentFile
) : DiskFolder {

    override fun find(name: String): DiskFolderEntry? {
        val found = dir.findFile(name) ?: return null
        return when {
            found.isDirectory -> DiskFolderEntry.Folder(DocumentDiskFolder(context, found))
            found.isFile -> DiskFolderEntry.File(DocumentDiskFile(context, found))
            else -> null
        }
    }

    override fun createFolder(name: String): DiskFolder? =
        dir.createDirectory(name)?.let { DocumentDiskFolder(context, it) }

    override fun createFile(name: String): DiskFolderFile? =
        dir.createFile(MIME_TYPE, name)?.let { DocumentDiskFile(context, it) }

    private class DocumentDiskFile(
        private val context: Context,
        private val file: DocumentFile
    ) : DiskFolderFile {
        override fun openTruncating(): OutputStream =
            context.contentResolver.openTruncatingOutput(file.uri)

        override fun delete() {
            file.delete()
        }
    }

    companion object {
        private const val MIME_TYPE = "application/octet-stream"

        fun open(context: Context, folderUri: Uri?): DiskFolderAccess {
            folderUri ?: return DiskFolderAccess.NotChosen
            return try {
                val root = DocumentFile.fromTreeUri(context, folderUri)
                if (root != null && root.exists() && root.isDirectory && root.canWrite()) {
                    DiskFolderAccess.Ready(DocumentDiskFolder(context, root))
                } else {
                    DiskFolderAccess.Unreachable
                }
            } catch (_: Exception) {
                DiskFolderAccess.Unreachable
            }
        }
    }
}
