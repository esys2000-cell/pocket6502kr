package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.FileSize
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.rainbowdev.pocket.controls.CustomInputProfile
import com.rainbowdev.pocket.controls.CustomInputProfileStore
import com.rainbowdev.pocket.controls.CustomProfilesViewModel
import com.rainbowdev.pocket.controls.ProfileNameAction
import com.rainbowdev.pocket.core.AppConfig
import com.rainbowdev.pocket.core.KeyboardCatalog
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.design.LocalAppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

/** The largest profile file IMPORT reads (1 MB). */
private const val MAX_PROFILE_IMPORT_BYTES = 1_048_576

/** What IMPORT offers in the file picker: the app's own type, and plain JSON or text. */
private fun importMimeTypes(config: AppConfig) =
    arrayOf(config.profileMimeType, "application/json", "text/plain", "application/octet-stream")

/** IMPORT and SHARE for custom-controls profiles. */
class ProfileTransfer internal constructor(
    /** Opens the file picker; the chosen file is imported. */
    val pickFileToImport: () -> Unit,
    /** Sends [profile] (of family [family]) to another app. */
    val share: (profile: CustomInputProfile, family: KeyboardLayout) -> Unit
)

/**
 * Wires profile IMPORT and SHARE. An imported profile must be for
 * [targetFamily] (the PROFILES tab, or the running machine's keyboard);
 * then the user names it. A profile opened from another app
 * ([PocketActivity.incomingProfileUri]) is imported once profiles are [loaded].
 */
@Composable
fun rememberProfileTransfer(
    profiles: CustomProfilesViewModel,
    loaded: Boolean,
    targetFamily: () -> KeyboardLayout
): ProfileTransfer {
    val context = LocalContext.current
    val config = LocalAppConfig.current
    val scope = rememberCoroutineScope()

    fun import(uri: Uri) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readLimitedText(MAX_PROFILE_IMPORT_BYTES)
                    } ?: error("Could not open profile")
                    CustomInputProfileStore.parseExport(json, profiles.keyboards)
                }
            }
            result.onSuccess { imported ->
                val family = imported.family
                if (family != targetFamily()) {
                    profiles.showError(
                        "This file contains an ${family.title} profile. " +
                            "Open the ${family.title} tab in PROFILES, then import it again."
                    )
                } else {
                    profiles.beginNameAction(action = ProfileNameAction.IMPORT, imported = imported)
                }
            }.onFailure {
                profiles.showError("Could not import profile: ${it.message}")
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let(::import)
    }

    val activity = context as? PocketActivity
    val incoming = activity?.incomingProfileUri
    LaunchedEffect(incoming, loaded) {
        if (incoming != null && loaded) {
            activity.consumeIncomingProfileUri()
            import(incoming)
        }
    }

    return ProfileTransfer(
        pickFileToImport = { picker.launch(importMimeTypes(config)) },
        share = { profile, family ->
            scope.launch {
                withContext(Dispatchers.IO) { runCatching { writeShareFile(context, config, profiles.keyboards, profile, family) } }
                    .onSuccess { uri -> context.startActivity(shareIntent(config, profile.name, uri)) }
                    .onFailure { profiles.showError("Could not share profile: ${it.message}") }
            }
        }
    )
}

/** Writes [profile] to a fresh file the share sheet can read. */
private fun writeShareFile(
    context: Context,
    config: AppConfig,
    keyboards: KeyboardCatalog,
    profile: CustomInputProfile,
    family: KeyboardLayout
): Uri {
    val directory = File(context.cacheDir, "shared_profiles").apply { mkdirs() }
    directory.listFiles()?.forEach { it.delete() }
    val safeName = profile.name.lowercase()
        .replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "custom" }
    val file = File(directory, "${config.appName.lowercase()}-$safeName${config.profileExtension}")
    file.writeText(CustomInputProfileStore.exportText(keyboards, family, profile))
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun shareIntent(config: AppConfig, name: String, uri: Uri): Intent {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = config.profileMimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(send, "Share custom profile")
}

private fun InputStream.readLimitedText(maxBytes: Int): String {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    var total = 0
    while (true) {
        val read = read(buffer)
        if (read < 0) break
        total += read
        require(total <= maxBytes) { "Profile file is larger than ${FileSize.text(maxBytes.toLong())}" }
        output.write(buffer, 0, read)
    }
    return output.toString(Charsets.UTF_8.name())
}
