package com.pocket6502.check

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.screenshots.TourDriver
import com.pocket6502.screenshots.TourError
import com.rainbowdev.pocket.media.DiskDocument
import com.rainbowdev.pocket.media.child
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Asimov Library against the live Asimov mirror, on the phone
 * (tools/check.bat online only: it needs the internet, and the mirror's
 * folders as they are). A disk is downloaded into the disk folder and
 * deleted after; one of that name already there stops the check first, so
 * none of the user's is replaced.
 */
@RunWith(AndroidJUnit4::class)
class OnlineCheck {

    @get:Rule
    val app = AppCheck.AppRule()

    /** Asimov's folders open from the library, and a disk tapped there is downloaded into the disk folder. */
    @Test
    fun anAsimovDiskDownloadsIntoTheDiskFolder() = app.check {
        val folder = writableDiskFolder()
        fun downloaded(): DiskDocument? = folder.child(folder.rootId, DISK)?.takeIf { !it.isDirectory }
        if (folder.child(folder.rootId, DISK) != null) throw TourError("$DISK is already in the disk folder: the check won't replace it")
        try {
            launch()
            openLibrary()
            openOnlineLibrary(AppleModel.FAMILY)
            var listed = ROOT_FIRST
            for (next in PATH) {
                waitListed(listed)
                scrollToAndTap(next.name, inList = listed)
                listed = next.firstListed
            }
            waitListed(listed)
            val name = scrollTo(DISK_SHOWN, listHolding(listed))
                ?.visibleBounds ?: throw TourError("no $DISK_SHOWN in Asimov's ${PATH.last().name} (on screen: ${textsOnScreen()})")
            findAllNow(By.text(DOWNLOAD)).firstOrNull { it.visibleBounds.centerY() in name.top..name.bottom }
                ?.click() ?: throw TourError("$DISK_SHOWN's row has no $DOWNLOAD")
            waitUntil("$DISK downloaded into the disk folder", DOWNLOAD_MS) { downloaded() != null }
            find(By.text(DONE)) ?: throw TourError("$DISK_SHOWN's row doesn't say $DONE (on screen: ${textsOnScreen()})")
        } finally {
            downloaded()?.let { folder.delete(it.documentId) }
        }
    }

    // --- Steps ---

    /** An Asimov folder's listing has come from the mirror: [firstListed] shows at its top. */
    private fun TourDriver.waitListed(firstListed: String) {
        find(By.text(firstListed), LISTING_MS) ?: throw TourError("no Asimov listing with $firstListed (on screen: ${textsOnScreen()})")
    }

    /** An Asimov folder, and the name listed first in it. */
    private data class AsimovFolder(val name: String, val firstListed: String)

    private companion object {
        /** Listed first in Asimov's images/, where the browser opens; [PATH] as on the mirror on 2026-11-08. */
        const val ROOT_FIRST = "apple1"
        /** The folders from images/ to [DISK]. */
        val PATH = listOf(AsimovFolder("games", "action"), AsimovFolder("board", "card_shark"))
        const val DISK = "a2sudoku.dsk"
        /** Asimov's rows show a disk's name without its extension. */
        const val DISK_SHOWN = "a2sudoku"
        const val DOWNLOAD = "⬇"
        const val DONE = "✓"
        /** A listing comes from the mirror within this. */
        const val LISTING_MS = 20_000L
        /** A 140 KB disk downloads within this. */
        const val DOWNLOAD_MS = 60_000L
    }
}
