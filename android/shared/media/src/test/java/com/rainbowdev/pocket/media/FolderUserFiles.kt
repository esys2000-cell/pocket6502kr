package com.rainbowdev.pocket.media

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URI

/** [UserFiles] as the files in [folder], by `file:` URI; those in [unwritable] refuse to be written. */
class FolderUserFiles(private val folder: File) : UserFiles {
    val unwritable = mutableSetOf<String>()

    /** Writes [name] holding [bytes]; its URI. */
    fun add(name: String, bytes: ByteArray): String = File(folder, name).apply { writeBytes(bytes) }.toURI().toString()

    /** The URI [name] would have, there or not. */
    fun uriOf(name: String): String = File(folder, name).toURI().toString()

    fun bytesAt(uri: String): ByteArray = fileAt(uri).readBytes()

    override fun openRead(uri: String): InputStream = fileAt(uri).inputStream()

    override fun reportedSize(uri: String): Long? = fileAt(uri).takeIf(File::isFile)?.length()

    override fun openReplace(uri: String): OutputStream {
        if (uri in unwritable) throw IOException("read-only")
        return fileAt(uri).outputStream()
    }

    override fun nameOf(uri: String): String? = uri.substringAfterLast('/').takeIf(String::isNotEmpty)

    private fun fileAt(uri: String) = File(URI(uri))
}
