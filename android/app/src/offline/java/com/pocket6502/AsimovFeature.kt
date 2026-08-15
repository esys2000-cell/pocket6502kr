package com.pocket6502

import android.content.Context
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.documentfile.provider.DocumentFile

@Suppress("UNUSED_PARAMETER")
object AsimovFeature {
    suspend fun cleanupTemporaryFiles(context: Context) = Unit

    @Composable
    fun LaunchButton(
        hasDiskFolder: Boolean,
        onOpen: () -> Unit,
        onRequireFolder: () -> Unit
    ) = Unit

    @Composable
    fun BrowserPanel(
        visible: Boolean,
        downloadFolder: DocumentFile?,
        onRefreshFolder: () -> Unit,
        onClose: () -> Unit,
        modifier: Modifier = Modifier
    ) {
        Spacer(modifier = modifier)
    }
}
