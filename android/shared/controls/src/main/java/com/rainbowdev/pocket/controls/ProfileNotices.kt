package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.KeyboardLayout

/**
 * What reading a profile found that doesn't stop it working: keys its
 * keyboard can't press ([UnpressableKeys]), and key labels cut to fit
 * ([KeyLabelRules.cuts]). An import says so, and the editor marks the keys;
 * a built-in profile may have none.
 */
data class ProfileNotices(
    val unpressableKeys: List<UnpressableKey> = emptyList(),
    val shortenedLabels: Int = 0
) {
    val isEmpty: Boolean get() = unpressableKeys.isEmpty() && shortenedLabels == 0

    /**
     * What the import tells the player, in counts only (the editor marks each
     * key), so it's as short with 55 keys as with 1: "3 keys are not valid on
     * the Commodore 64. They are highlighted in the editor. 1 key label was
     * shortened to fit." Empty when there's nothing to tell.
     */
    fun text(machine: String): String = listOfNotNull(
        unpressableKeys.size.takeIf { it > 0 }?.let { keys ->
            if (keys == 1) "1 key is not valid on the $machine. It is highlighted in the editor."
            else "$keys keys are not valid on the $machine. They are highlighted in the editor."
        },
        shortenedLabels.takeIf { it > 0 }?.let { labels ->
            if (labels == 1) "1 key label was shortened to fit." else "$labels key labels were shortened to fit."
        }
    ).joinToString(" ")

    companion object {
        val NONE = ProfileNotices()
    }
}

/** An export read ([CustomInputProfileStore.parseExport]): its keyboard, its profile, and what reading it found. */
data class ImportedProfile(val family: KeyboardLayout, val profile: CustomInputProfile, val notices: ProfileNotices)
