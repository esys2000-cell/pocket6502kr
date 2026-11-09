package com.rainbowdev.pocket.media

import android.net.Uri

/**
 * The disk browser opened to choose a disk for something other than a drive
 * (the IIgs System disk): [prompt] is shown in place of the drives, and
 * the disk tapped goes to [onChosen]. Any file can be chosen.
 */
class DiskChoice(
    val prompt: String,
    val onChosen: (uri: Uri, name: String, folderPath: String?) -> Unit
)

/** Opens the disk browser for a [DiskChoice]: from its drive panel, or from elsewhere (it opens). */
fun interface DiskChooser {
    fun choose(choice: DiskChoice)
}
