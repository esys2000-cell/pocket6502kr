package com.rainbowdev.pocket.media

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream

/** [UserFiles] as Android's documents, the URIs the user's folder gave. */
class DocumentUserFiles(private val resolver: ContentResolver) : UserFiles {
    // A file that isn't there now throws FileNotFound, IllegalArgument ("is
    // not a child of") or Security, depending on the storage.
    override fun openRead(uri: String): InputStream =
        resolver.openInputStream(Uri.parse(uri)) ?: throw FileNotFoundException(uri)

    override fun reportedSize(uri: String): Long? = runCatching {
        resolver.query(Uri.parse(uri), arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }
    }.getOrNull()

    // Disk images keep their size when written, so a provider that ignores
    // truncation (the "w" fallback) still ends up with the correct bytes.
    override fun openReplace(uri: String): OutputStream = resolver.openTruncatingOutput(Uri.parse(uri))

    override fun nameOf(uri: String): String? = Uri.parse(uri).lastPathSegment?.substringAfterLast('/')
}
