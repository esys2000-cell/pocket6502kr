@file:OptIn(ExperimentalFoundationApi::class)

package com.rainbowdev.pocket.controls

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rainbowdev.pocket.core.KeyboardCatalog
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.design.FindState
import com.rainbowdev.pocket.design.components.FindBar
import com.rainbowdev.pocket.design.components.rememberUniqueKeys
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable

@Composable
fun CustomProfileManager(
    profiles: List<CustomInputProfile>,
    /** IDs of the profiles that ship with the app (read-only). */
    builtInIds: Set<String>,
    activeProfileId: String?,
    emulatorFamily: KeyboardLayout,
    keyboards: KeyboardCatalog,
    loading: Boolean,
    manager: CustomProfileDestination.Manager,
    onUse: (CustomInputProfile) -> Unit,
    /** EDIT: make it the active profile and open it in the editor. */
    onEdit: (CustomInputProfile) -> Unit,
    onNew: () -> Unit,
    onDuplicate: (CustomInputProfile) -> Unit,
    onRename: (CustomInputProfile) -> Unit,
    onDelete: (CustomInputProfile) -> Unit,
    onShare: (CustomInputProfile) -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
    onFamilySelect: (KeyboardLayout) -> Unit,
    onSelect: (String?) -> Unit,
    onFindChange: (FindState) -> Unit
) {
    val find = manager.find
    val selectedProfileId = manager.selectedId
    LaunchedEffect(profiles, activeProfileId) {
        if (profiles.none { it.id == selectedProfileId }) {
            onSelect(
                profiles.firstOrNull { it.id == activeProfileId }?.id
                ?: profiles.firstOrNull()?.id
            )
        }
    }
    val displayedProfiles = remember(profiles, activeProfileId, find, manager.family) {
        val filtered = profiles
            .filter { find.matches(it.name) }
            // Gamepad, the starting profile, before the games; then by name.
            .sortedWith(compareBy({ it.id != manager.family.gamepadProfileId }, { it.name.lowercase() }))
        val active = filtered.firstOrNull { it.id == activeProfileId }
        val ordered = if (active == null) filtered else listOf(active) + filtered.filterNot { it.id == active.id }
        // The player's own profiles first, then the ones that ship with the app.
        ordered.filterNot { it.id in builtInIds } + ordered.filter { it.id in builtInIds }
    }
    val ownCount = profiles.count { it.id !in builtInIds }
    val builtInCount = profiles.size - ownCount
    LaunchedEffect(displayedProfiles) {
        if (displayedProfiles.none { it.id == selectedProfileId }) {
            onSelect(displayedProfiles.firstOrNull()?.id)
        }
    }
    val selectedProfile = profiles.firstOrNull { it.id == selectedProfileId }

    Surface(
        color = PocketTheme.colors.Background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "<  PROFILES",
                    color = PocketTheme.colors.PhosphorBright,
                    fontFamily = PocketTheme.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .phosphorClickable(onClick = onDismiss)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
                Spacer(Modifier.width(12.dp))
                FindBar(
                    find = find,
                    onChange = onFindChange,
                    placeholder = "SEARCH PROFILES",
                    shown = displayedProfiles.size,
                    total = profiles.size
                ) {
                    Text(
                        text = "$ownCount MINE · $builtInCount BUILT-IN",
                        color = PocketTheme.colors.PhosphorMuted,
                        fontFamily = PocketTheme.fontFamily,
                        fontSize = 10.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            ProfileFamilyTabs(
                keyboards = keyboards,
                selected = manager.family,
                enabled = !loading,
                onSelect = onFamilySelect,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (manager.family == emulatorFamily) {
                    "COMPATIBLE WITH CURRENT MODEL"
                } else {
                    "${manager.family.tabLabel} PROFILES · SWITCH MODEL IN SYS > MODEL TO USE THEM"
                },
                color = PocketTheme.colors.PhosphorMuted,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 9.sp
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .border(1.dp, PocketTheme.colors.Divider, RoundedCornerShape(5.dp))
                    .background(PocketTheme.colors.Panel)
            ) {
                if (loading) {
                    Text(
                        text = "LOADING ${manager.family.tabLabel} PROFILES",
                        color = PocketTheme.colors.PhosphorMuted,
                        fontFamily = PocketTheme.fontFamily,
                        fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else if (displayedProfiles.isEmpty()) {
                    Text(
                        text = if (profiles.isEmpty()) {
                            "NO CUSTOM PROFILES"
                        } else {
                            "NO MATCHING PROFILES"
                        },
                        color = PocketTheme.colors.PhosphorMuted,
                        fontFamily = PocketTheme.fontFamily,
                        fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    val ownRows = displayedProfiles.filterNot { it.id in builtInIds }
                    val builtInRows = displayedProfiles.filter { it.id in builtInIds }
                    // Profile ids come from files (imports too): a repeat mustn't crash the list.
                    val ownKeys = rememberUniqueKeys(ownRows, what = "profile", prefix = "own:") { it.id }
                    val builtInKeys = rememberUniqueKeys(builtInRows, what = "profile", prefix = "builtin:") { it.id }
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        // Each section's header stays pinned at the top while its
                        // rows scroll under it, so the player always knows which
                        // list they're in.
                        listOf(
                            Triple("MY PROFILES", ownRows, ownKeys),
                            Triple("BUILT-IN · USE OR DUPLICATE TO CHANGE", builtInRows, builtInKeys)
                        ).forEach { (title, rows, keys) ->
                            if (rows.isEmpty()) return@forEach
                            stickyHeader(key = "header-$title") { ProfileSectionHeader(title) }
                            items(count = rows.size, key = { keys[it] }) { index ->
                                val profile = rows[index]
                                ProfileRow(
                                    profile = profile,
                                    builtIn = profile.id in builtInIds,
                                    active = profile.id == activeProfileId,
                                    selected = profile.id == selectedProfileId,
                                    onSelect = { onSelect(profile.id) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProfileManagerAction(
                    "USE",
                    selectedProfile != null && manager.family == emulatorFamily,
                    { selectedProfile?.let(onUse) },
                    Modifier.weight(1f)
                )
                ProfileManagerAction(
                    "EDIT",
                    selectedProfile != null && manager.family == emulatorFamily,
                    { selectedProfile?.let(onEdit) },
                    Modifier.weight(1f)
                )
                ProfileManagerAction("NEW", true, onNew, Modifier.weight(1f))
                ProfileManagerAction(
                    "DUPLICATE",
                    selectedProfile != null,
                    { selectedProfile?.let(onDuplicate) },
                    Modifier.weight(1f)
                )
                ProfileManagerAction(
                    "RENAME",
                    selectedProfile != null && selectedProfile.id !in builtInIds,
                    { selectedProfile?.let(onRename) },
                    Modifier.weight(1f)
                )
                ProfileManagerAction(
                    "DELETE",
                    selectedProfile != null && selectedProfile.id !in builtInIds,
                    { selectedProfile?.let(onDelete) },
                    Modifier.weight(1f)
                )
                ProfileManagerAction(
                    "SHARE",
                    selectedProfile != null,
                    { selectedProfile?.let(onShare) },
                    Modifier.weight(1f)
                )
                ProfileManagerAction("IMPORT", true, onImport, Modifier.weight(1f))
            }
        }
    }
}

/**
 * One tab per keyboard family a model in SYS > MODEL uses: the same tabs in
 * PROFILES and when naming a new profile.
 */
@Composable
fun ProfileFamilyTabs(
    keyboards: KeyboardCatalog,
    selected: KeyboardLayout,
    enabled: Boolean,
    onSelect: (KeyboardLayout) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        keyboards.all.forEach { family ->
            ProfileFamilyTab(
                label = family.tabLabel,
                selected = selected == family,
                enabled = enabled,
                onClick = { onSelect(family) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ProfileFamilyTab(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(5.dp))
            .background(
                if (selected) PocketTheme.colors.ActiveFill else PocketTheme.colors.PanelRaised
            )
            .border(
                1.dp,
                if (selected) PocketTheme.colors.Phosphor else PocketTheme.colors.Divider,
                RoundedCornerShape(5.dp)
            )
            .then(if (enabled) Modifier.phosphorClickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = when {
                !enabled -> PocketTheme.colors.PhosphorMuted
                selected -> PocketTheme.colors.PhosphorBright
                else -> PocketTheme.colors.Phosphor
            },
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp
        )
    }
}

@Composable
fun ProfileManagerAction(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(5.dp))
            .background(PocketTheme.colors.PanelRaised)
            .border(
                1.dp,
                if (enabled) PocketTheme.colors.PhosphorDim else PocketTheme.colors.Divider,
                RoundedCornerShape(5.dp)
            )
            .then(if (enabled) Modifier.phosphorClickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) PocketTheme.colors.Phosphor else PocketTheme.colors.PhosphorMuted,
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
fun ProfileNameDialog(
    title: String,
    value: String,
    error: String,
    existingProfileName: String?,
    family: KeyboardLayout,
    keyboards: KeyboardCatalog,
    familyEditable: Boolean,
    busy: Boolean,
    confirmLabel: String,
    onValueChange: (String) -> Unit,
    onFamilyChange: (KeyboardLayout) -> Unit,
    onConfirm: () -> Unit,
    onUseExisting: () -> Unit,
    onDismiss: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        withFrameNanos { }
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = PocketTheme.colors.Panel,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .width(if (existingProfileName != null) 500.dp else 360.dp)
                .border(1.dp, PocketTheme.colors.Divider, RoundedCornerShape(8.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = title,
                    color = PocketTheme.colors.PhosphorBright,
                    fontFamily = PocketTheme.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (familyEditable) "PROFILE FAMILY" else "PROFILE FAMILY · FIXED",
                    color = PocketTheme.colors.PhosphorMuted,
                    fontFamily = PocketTheme.fontFamily,
                    fontSize = 9.sp
                )
                Spacer(Modifier.height(5.dp))
                if (familyEditable) {
                    ProfileFamilyTabs(
                        keyboards = keyboards,
                        selected = family,
                        enabled = !busy,
                        onSelect = onFamilyChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                    )
                } else {
                    Text(
                        text = family.tabLabel,
                        color = PocketTheme.colors.PhosphorBright,
                        fontFamily = PocketTheme.fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                PocketTheme.colors.Divider,
                                RoundedCornerShape(4.dp)
                            )
                            .background(PocketTheme.colors.PanelRaised)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = keyboards.worksWith(family),
                    color = PocketTheme.colors.PhosphorMuted,
                    fontFamily = PocketTheme.fontFamily,
                    fontSize = 9.sp
                )
                Spacer(Modifier.height(12.dp))
                BasicTextField(
                    value = value,
                    onValueChange = {
                        onValueChange(it.take(CUSTOM_PROFILE_NAME_MAX_LENGTH))
                    },
                    singleLine = true,
                    enabled = !busy,
                    textStyle = TextStyle(
                        color = PocketTheme.colors.PhosphorBright,
                        fontFamily = PocketTheme.fontFamily,
                        fontSize = 12.sp
                    ),
                    cursorBrush = SolidColor(PocketTheme.colors.Phosphor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onConfirm() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PocketTheme.colors.PhosphorDim, RoundedCornerShape(4.dp))
                        .background(PocketTheme.colors.EditorBg, RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                        .focusRequester(focusRequester)
                )
                if (error.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = error,
                        color = PocketTheme.colors.Error,
                        fontFamily = PocketTheme.fontFamily,
                        fontSize = 10.sp
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(onClick = onDismiss, enabled = !busy) {
                        Text("CANCEL", fontFamily = PocketTheme.fontFamily)
                    }
                    Spacer(Modifier.width(8.dp))
                    if (existingProfileName != null) {
                        Button(onClick = onUseExisting, enabled = !busy) {
                            Text("SELECT EXISTING", fontFamily = PocketTheme.fontFamily)
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Button(
                        onClick = onConfirm,
                        enabled = !busy && existingProfileName == null
                    ) {
                        Text(confirmLabel, fontFamily = PocketTheme.fontFamily)
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmProfileDeleteDialog(
    profileName: String,
    inUse: Boolean,
    busy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = PocketTheme.colors.Panel,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.border(
                1.dp,
                PocketTheme.colors.Divider,
                RoundedCornerShape(8.dp)
            )
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "DELETE PROFILE?",
                    color = PocketTheme.colors.Error,
                    fontFamily = PocketTheme.fontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = profileName,
                    color = PocketTheme.colors.PhosphorBright,
                    fontFamily = PocketTheme.fontFamily
                )
                if (inUse) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "This is your selected profile. Custom controls will be " +
                            "turned off until you choose another profile.",
                        color = PocketTheme.colors.PhosphorBright,
                        fontFamily = PocketTheme.fontFamily
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(onClick = onDismiss, enabled = !busy) {
                        Text("CANCEL", fontFamily = PocketTheme.fontFamily)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onConfirm, enabled = !busy) {
                        Text("DELETE", fontFamily = PocketTheme.fontFamily)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileRow(
    profile: CustomInputProfile,
    builtIn: Boolean,
    active: Boolean,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(
                when {
                    selected -> PocketTheme.colors.ActiveFill
                    active -> PocketTheme.colors.Phosphor.copy(alpha = 0.08f)
                    else -> Color.Transparent
                }
            )
            .phosphorClickable(onClick = onSelect)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = profile.name,
            color = if (active || selected) {
                PocketTheme.colors.PhosphorBright
            } else {
                PocketTheme.colors.Phosphor
            },
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (builtIn) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = "BUILT-IN",
                color = PocketTheme.colors.Phosphor,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 10.sp
            )
        }
        if (active) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = "ACTIVE",
                color = PocketTheme.colors.Phosphor,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 10.sp
            )
        }
        if (selected) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = "SELECTED",
                color = PocketTheme.colors.Amber,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 10.sp
            )
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(PocketTheme.colors.Divider)
    )
}

@Composable
private fun ProfileSectionHeader(label: String) {
    Text(
        text = label,
        color = PocketTheme.colors.PhosphorMuted,
        fontFamily = PocketTheme.fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 9.sp,
        modifier = Modifier
            .fillMaxWidth()
            .background(PocketTheme.colors.PanelRaised)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    )
}

/** Shown when the pencil is tapped while a built-in profile is in use. */
@Composable
fun CopyBuiltInDialog(
    profileName: String,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = PocketTheme.colors.Panel,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .width(400.dp)
                .border(1.dp, PocketTheme.colors.Divider, RoundedCornerShape(8.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "BUILT-IN PROFILE",
                    color = PocketTheme.colors.PhosphorBright,
                    fontFamily = PocketTheme.fontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "\"$profileName\" comes with Pocket6502 and can't be changed. " +
                        "Make your own copy to edit? The built-in one stays as it is " +
                        "and keeps getting updates.",
                    color = PocketTheme.colors.PhosphorBright,
                    fontFamily = PocketTheme.fontFamily,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    Button(onClick = onDismiss) {
                        Text("CANCEL", fontFamily = PocketTheme.fontFamily)
                    }
                    Button(onClick = onCopy) {
                        Text("MAKE A COPY", fontFamily = PocketTheme.fontFamily)
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileErrorDialog(message: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = PocketTheme.colors.Panel,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.border(
                1.dp,
                PocketTheme.colors.Error,
                RoundedCornerShape(8.dp)
            )
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "CUSTOM PROFILE ERROR",
                    color = PocketTheme.colors.Error,
                    fontFamily = PocketTheme.fontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    color = PocketTheme.colors.PhosphorBright,
                    fontFamily = PocketTheme.fontFamily,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(onClick = onDismiss) {
                        Text("OK", fontFamily = PocketTheme.fontFamily)
                    }
                }
            }
        }
    }
}
