package com.pocket6502.disk.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile

/** One file or folder in a disk folder, read with [FolderLister]. */
data class FolderEntry(
    val name: String,
    val documentId: String,
    val uri: Uri,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long
) {
    val extension: String get() = name.substringAfterLast('.', "").lowercase()
}

/**
 * Reads a disk folder with one query to Android's document service, rather
 * than one request per file and property as [DocumentFile.listFiles] plus
 * name / isDirectory / isFile do. Call off the main thread.
 */
object FolderLister {

    private val COLUMNS = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_SIZE,
        DocumentsContract.Document.COLUMN_LAST_MODIFIED
    )

    /** The document ID of [folder], or null if it isn't a document in a tree. */
    fun documentId(folder: DocumentFile): String? = runCatching {
        DocumentsContract.getDocumentId(folder.uri)
    }.getOrNull()

    /**
     * Everything directly inside the folder [folderDocumentId] of the tree
     * [treeUri], or null if it can't be read.
     */
    fun list(context: Context, treeUri: Uri, folderDocumentId: String): List<FolderEntry>? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folderDocumentId)
        return runCatching {
            context.contentResolver.query(childrenUri, COLUMNS, null, null, null)?.use { cursor ->
                val out = ArrayList<FolderEntry>(cursor.count.coerceAtLeast(0))
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val mime = cursor.getString(2)
                    out += FolderEntry(
                        name = name,
                        documentId = id,
                        uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id),
                        isDirectory = mime == DocumentsContract.Document.MIME_TYPE_DIR,
                        size = if (cursor.isNull(3)) 0L else cursor.getLong(3),
                        lastModified = if (cursor.isNull(4)) 0L else cursor.getLong(4)
                    )
                }
                out
            }
        }.getOrNull()
    }

    /**
     * When the folder itself last changed, or 0 if the storage doesn't say.
     * One small query: used to tell whether files were added, removed or
     * renamed since the cards were built.
     */
    fun lastModified(context: Context, treeUri: Uri, folderDocumentId: String): Long {
        val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, folderDocumentId)
        return runCatching {
            context.contentResolver.query(
                uri, arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else 0L
            } ?: 0L
        }.getOrDefault(0L)
    }

    /** A [DocumentFile] for a subfolder, for code that still works with them. */
    fun folderFile(context: Context, entry: FolderEntry): DocumentFile? =
        DocumentFile.fromTreeUri(context, entry.uri)
}
