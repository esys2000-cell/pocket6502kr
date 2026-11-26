package com.rainbowdev.pocket.roms

import java.io.File

/**
 * Fetches a file a [RomSpec] says where to get ([RomSpec.download]): the
 * online flavour's, over the internet; none in a build without it, whose
 * ROM SETUP then says where to get the file instead.
 */
fun interface RomDownloads {
    /** [url]'s file into [into]. Throws when it can't be fetched. */
    suspend fun download(url: String, into: File)
}
