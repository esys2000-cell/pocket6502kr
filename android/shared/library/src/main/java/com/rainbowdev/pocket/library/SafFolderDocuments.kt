package com.rainbowdev.pocket.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

/** [FolderDocuments] of the disk folder [treeUri], through Android's document service. */
class SafFolderDocuments(private val context: Context, private val treeUri: Uri) : FolderDocuments {

    private val resolver get() = context.contentResolver

    private fun uri(documentId: String): Uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)

    override fun list(folderId: String): List<FolderDocuments.Child>? =
        FolderLister.list(context, treeUri, folderId)?.map { FolderDocuments.Child(it.name, it.documentId, it.isDirectory) }

    override fun lastModified(folderId: String): Long = FolderLister.lastModified(context, treeUri, folderId)

    override fun rename(documentId: String, name: String): String? = runCatching {
        DocumentsContract.renameDocument(resolver, uri(documentId), name)?.let(DocumentsContract::getDocumentId)
    }.getOrNull()

    override fun delete(documentId: String): Boolean =
        runCatching { DocumentsContract.deleteDocument(resolver, uri(documentId)) }.getOrDefault(false)

    override fun isInside(documentId: String, folderId: String): Boolean =
        runCatching { DocumentsContract.isChildDocument(resolver, uri(folderId), uri(documentId)) }.getOrDefault(false)

    companion object {
        /** The disk in [drive], from its file [uri]; null when [uri] isn't a document of the storage. */
        fun diskInUse(drive: String, fileName: String, uri: String): DiskInUse? =
            runCatching { DocumentsContract.getDocumentId(Uri.parse(uri)) }.getOrNull()
                ?.let { DiskInUse(drive, fileName, it) }
    }
}
