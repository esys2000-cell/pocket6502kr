package com.rainbowdev.pocket.controls

import android.content.Context
import android.util.Log
import com.rainbowdev.pocket.core.KeyboardCatalog
import com.rainbowdev.pocket.core.KeyboardLayout

/**
 * Game profiles that ship with the app (JSON files in assets/game_profiles,
 * in the same format as an exported profile).
 *
 * They are read from the app each time and never saved to the phone, so they
 * are always the version that came with this release of the app. They can be
 * used, duplicated and shared, but not changed, renamed or deleted: to change
 * one, the player duplicates it and edits their own copy.
 *
 * Each file is for one machine (its "keyboardFamily") and is listed only
 * under that machine. A game offered on both has two files, e.g.
 * lode-runner.json (Apple IIe) and lode-runner-ii.json (Apple II); a game
 * can also ship for just one of them.
 */
object BuiltInProfiles {
    const val ASSET_DIRECTORY = "game_profiles"

    /**
     * Built-in profile IDs start with this; profiles the player makes use UUIDs.
     *
     * A built-in's ID is permanent: bookmarks and the "profile in use"
     * setting store it, so renaming or removing a shipped ID silently breaks
     * them for every player. To retire a game, keep its file. To fix one,
     * change the file but keep the ID. The family's tests list every
     * shipped ID, and fail the build if one disappears; add each new game's
     * ID there.
     */
    const val ID_PREFIX = "game-"

    private const val TAG = "BuiltInProfiles"

    /** True for IDs reserved for built-ins (used to guard saved files). */
    fun isBuiltIn(profileId: String?): Boolean = profileId?.startsWith(ID_PREFIX) == true

    /** The built-in profiles for [family]; [keyboards] reads each file's keyboard. */
    fun list(context: Context, family: KeyboardLayout, keyboards: KeyboardCatalog): List<CustomInputProfile> =
        forFamily(readBundled(context, keyboards), family)

    /** The bundled profiles made for [family], one per ID. */
    fun forFamily(
        bundled: List<Pair<KeyboardLayout, CustomInputProfile>>,
        family: KeyboardLayout
    ): List<CustomInputProfile> = bundled
        .filter { (fileFamily, _) -> fileFamily == family }
        .map { it.second }
        .distinctBy { it.id }

    private fun readBundled(context: Context, keyboards: KeyboardCatalog): List<Pair<KeyboardLayout, CustomInputProfile>> {
        val names = runCatching { context.assets.list(ASSET_DIRECTORY) }
            .getOrNull().orEmpty()
            .filter { it.endsWith(".json", ignoreCase = true) }
            .sorted()
        return names.mapNotNull { name ->
            runCatching {
                val json = context.assets.open("$ASSET_DIRECTORY/$name")
                    .bufferedReader().use { it.readText() }
                parse(json, keyboards)
            }.onFailure {
                Log.e(TAG, "Invalid built-in profile $name", it)
            }.getOrNull()
        }
    }

    /**
     * Parses one built-in file; it must be a valid export with a built-in ID,
     * and with nothing a player's import would be told about ([ProfileNotices]):
     * every key one its keyboard presses, every label whole.
     */
    fun parse(json: String, keyboards: KeyboardCatalog): Pair<KeyboardLayout, CustomInputProfile> {
        val (family, profile, notices) = CustomInputProfileStore.parseExport(json, keyboards)
        require(profile.id.startsWith(ID_PREFIX)) {
            "Built-in profile IDs must start with $ID_PREFIX"
        }
        require(notices.unpressableKeys.isEmpty()) {
            "Built-in ${profile.id} has keys the ${family.title} can't press: " +
                notices.unpressableKeys.joinToString { "${it.action} at ${it.place}" }
        }
        require(notices.shortenedLabels == 0) {
            "Built-in ${profile.id} has ${notices.shortenedLabels} key labels too long to fit (${KeyLabelRules.MAX_LINES} lines of ${KeyLabelRules.MAX_CHARS_PER_LINE})"
        }
        return family to profile
    }
}
