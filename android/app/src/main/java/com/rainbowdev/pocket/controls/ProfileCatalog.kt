package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.KeyboardLayout

/** The player's saved profiles (files on the phone). Never holds built-ins. */
interface ProfileStorage {
    fun list(family: KeyboardLayout): Result<CustomInputProfileCatalog>
    fun save(family: KeyboardLayout, profile: CustomInputProfile): Result<Unit>
    fun delete(family: KeyboardLayout, profileId: String): Result<Unit>
}

/**
 * The profile list the app shows: the player's saved profiles plus the
 * built-in ones, which can't be saved over or deleted.
 *
 * Plain Kotlin, so its rules can be tested without a phone.
 */
class ProfileCatalog(
    private val storage: ProfileStorage,
    private val builtIns: (KeyboardLayout) -> List<CustomInputProfile>
) {
    /**
     * Saved profiles plus built-ins, with the built-in IDs listed. A saved
     * file with a built-in ID (left by an old dev build) is ignored, so the
     * shipped version always wins.
     */
    fun load(family: KeyboardLayout): Result<CustomInputProfileCatalog> =
        storage.list(family).map { stored ->
            val shipped = runCatching { builtIns(family) }.getOrDefault(emptyList())
            val own = stored.profiles.filterNot { BuiltInProfiles.isBuiltIn(it.id) }
            stored.copy(
                profiles = own + shipped,
                builtInIds = shipped.map { it.id }.toSet()
            )
        }

    fun save(family: KeyboardLayout, profile: CustomInputProfile): Result<Unit> =
        if (BuiltInProfiles.isBuiltIn(profile.id)) {
            Result.failure(IllegalArgumentException("Built-in profiles can't be changed"))
        } else {
            storage.save(family, profile)
        }

    fun delete(family: KeyboardLayout, profileId: String): Result<Unit> =
        if (BuiltInProfiles.isBuiltIn(profileId)) {
            Result.failure(IllegalArgumentException("Built-in profiles can't be deleted"))
        } else {
            storage.delete(family, profileId)
        }
}
