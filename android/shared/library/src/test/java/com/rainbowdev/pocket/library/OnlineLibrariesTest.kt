package com.rainbowdev.pocket.library

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.ModelFamily
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.media.DiskPlace
import org.junit.Assert.assertEquals
import org.junit.Test

/** ONLINE LIBRARIES' order ([onlineLibrariesInOrder]). */
class OnlineLibrariesTest {
    private class Library(override val family: ModelFamily, site: String) : OnlineLibrary {
        override val sites = listOf(site)
        override suspend fun cleanupTemporaryFiles(context: Context) = Unit

        @Composable
        override fun BrowserPanel(
            visible: Boolean, downloadFolder: DiskPlace?, onSaved: (DownloadSaved) -> Unit,
            onUp: () -> Unit, onClose: () -> Unit, modifier: Modifier
        ) = Unit
    }

    private val orbArchive = Library(OrbModel.FAMILY, "Orb archive")
    private val kitArchive = Library(KitModel.FAMILY, "Kit archive")
    private val kitMirror = Library(KitModel.FAMILY, "Kit mirror")
    private val app = listOf(orbArchive, kitArchive, kitMirror)

    @Test
    fun theRunningMachinesLibrariesComeFirstEachInTheAppsOrder() {
        assertEquals(listOf(kitArchive, kitMirror, orbArchive), onlineLibrariesInOrder(app, KitModel.FAMILY))
    }

    @Test
    fun withNoneForTheRunningMachineTheAppsOrderStands() {
        val other = ModelFamily("other", "OTHER", settingKey = null)
        assertEquals(app, onlineLibrariesInOrder(app, other))
        assertEquals(app, onlineLibrariesInOrder(app, running = null))
    }
}
