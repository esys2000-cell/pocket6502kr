package com.rainbowdev.pocket.online

import com.rainbowdev.pocket.design.hints.HintGesture
import com.rainbowdev.pocket.design.hints.HintId
import com.rainbowdev.pocket.design.hints.HintLayer
import com.rainbowdev.pocket.design.hints.HintSpec
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.PlacedHint

/**
 * The online libraries' browser's hints, first among the library's. Their
 * ids are saved on phones as seen, so they keep their `asimov_` names.
 */
object OnlineHints {
    /** The ⬇ of the first file not downloaded yet. */
    val DOWNLOAD_TARGET = HintTarget("ONLINE_DOWNLOAD", HintLayer.LIBRARY)
    /** The ZIP KEPT of the first zip kept whole (no disks in it). */
    val ZIP_KEPT_TARGET = HintTarget("ONLINE_ZIP_KEPT", HintLayer.LIBRARY)

    val PLACED = listOf(
        PlacedHint(
            before = HintId.LIBRARY_BUILDING,
            HintSpec(
                id = HintId("asimov_download"),
                target = DOWNLOAD_TARGET,
                title = "DOWNLOAD IT",
                text = "Tap ⬇ to download the file into your folder. A .zip is unzipped for you: " +
                    "its disks are saved as their own files.",
                gesture = HintGesture.TAP
            )
        ),
        PlacedHint(
            before = HintId.LIBRARY_BUILDING,
            HintSpec(
                id = HintId("asimov_zip_kept"),
                target = ZIP_KEPT_TARGET,
                title = "ZIP KEPT",
                text = "This zip has no disks the app can use (music, documents, or disks in another format), " +
                    "so it's saved in your folder as it is. Its files are listed under its name."
            )
        )
    )
}
