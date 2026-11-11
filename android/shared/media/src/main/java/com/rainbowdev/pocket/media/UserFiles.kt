package com.rainbowdev.pocket.media

import java.io.InputStream
import java.io.OutputStream

/**
 * The user's own files, named by URI string: where [DiskSlotManager] reads
 * disks from and writes their changes back to. [DocumentUserFiles] in the
 * app; a folder in tests.
 */
interface UserFiles {
    /** Opens [uri] to read; throws when it isn't there now (renamed, moved, deleted, no access). */
    fun openRead(uri: String): InputStream
    /** The size the storage reports for [uri], or null if it doesn't say. */
    fun reportedSize(uri: String): Long?
    /** Opens [uri] to replace what it holds. */
    fun openReplace(uri: String): OutputStream
    /** The file name at the end of [uri], if it has one. */
    fun nameOf(uri: String): String?
}
