package com.rainbowdev.pocket.media

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.documentfile.provider.DocumentFile
import java.io.OutputStream

/**
 * [DiskFolder] over the folder [tree] the user picked with the system file
 * picker, through Android's document service. Two are equal when they're
 * of the same folder.
 */
class DocumentDiskFolder(private val context: Context, private val tree: Uri) : DiskFolder {

    private val resolver get() = context.contentResolver

    override val treeUri: String = tree.toString()

    override val rootId: String = DocumentsContract.getTreeDocumentId(tree)

    private fun documentUri(documentId: String): Uri = DocumentsContract.buildDocumentUriUsingTree(tree, documentId)

    /**
     * One query to the document service, rather than one request per file
     * and property as [DocumentFile.listFiles] plus name / isDirectory do.
     */
    override fun list(folderId: String): List<DiskDocument>? = runCatching {
        resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, folderId), COLUMNS, null, null, null)
            ?.use { cursor ->
                val out = ArrayList<DiskDocument>(cursor.count.coerceAtLeast(0))
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val flags = if (cursor.isNull(5)) 0 else cursor.getInt(5)
                    out += DiskDocument(
                        name = name,
                        documentId = id,
                        uri = documentUri(id).toString(),
                        isDirectory = cursor.getString(2) == Document.MIME_TYPE_DIR,
                        size = if (cursor.isNull(3)) 0L else cursor.getLong(3),
                        lastModified = if (cursor.isNull(4)) 0L else cursor.getLong(4),
                        canRename = (flags and Document.FLAG_SUPPORTS_RENAME) != 0,
                        canDelete = (flags and Document.FLAG_SUPPORTS_DELETE) != 0
                    )
                }
                out
            }
    }.getOrNull()

    override fun lastModified(folderId: String): Long = runCatching {
        resolver.query(documentUri(folderId), arrayOf(Document.COLUMN_LAST_MODIFIED), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else 0L
        } ?: 0L
    }.getOrDefault(0L)

    override fun createFolder(parentId: String, name: String): String? = create(parentId, Document.MIME_TYPE_DIR, name)

    override fun createFile(parentId: String, name: String): String? = create(parentId, FILE_MIME_TYPE, name)

    private fun create(parentId: String, mimeType: String, name: String): String? = runCatching {
        DocumentsContract.createDocument(resolver, documentUri(parentId), mimeType, name)?.let(DocumentsContract::getDocumentId)
    }.getOrNull()

    override fun openTruncating(documentId: String): OutputStream = resolver.openTruncatingOutput(documentUri(documentId))

    override fun rename(documentId: String, name: String): String? = runCatching {
        DocumentsContract.renameDocument(resolver, documentUri(documentId), name)?.let(DocumentsContract::getDocumentId)
    }.getOrNull()

    override fun delete(documentId: String): Boolean =
        runCatching { DocumentsContract.deleteDocument(resolver, documentUri(documentId)) }.getOrDefault(false)

    override fun isInside(documentId: String, folderId: String): Boolean = runCatching {
        DocumentsContract.isChildDocument(resolver, documentUri(folderId), documentUri(documentId))
    }.getOrDefault(false)

    override fun uri(documentId: String): String = documentUri(documentId).toString()

    override fun documentIdOf(uri: String): String? = runCatching { DocumentsContract.getDocumentId(Uri.parse(uri)) }.getOrNull()

    override fun equals(other: Any?): Boolean = other is DocumentDiskFolder && other.treeUri == treeUri

    override fun hashCode(): Int = treeUri.hashCode()

    override fun toString(): String = "DocumentDiskFolder($treeUri)"

    companion object {
        private const val FILE_MIME_TYPE = "application/octet-stream"

        private val COLUMNS = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_FLAGS
        )

        /** The folder at [folderUri] to write into, or why not. */
        fun open(context: Context, folderUri: Uri?): DiskFolderAccess {
            folderUri ?: return DiskFolderAccess.NotChosen
            return try {
                val root = DocumentFile.fromTreeUri(context, folderUri)
                if (root != null && root.exists() && root.isDirectory && root.canWrite()) {
                    DiskFolderAccess.Ready(DocumentDiskFolder(context, folderUri))
                } else {
                    DiskFolderAccess.Unreachable
                }
            } catch (_: Exception) {
                DiskFolderAccess.Unreachable
            }
        }
    }
}
