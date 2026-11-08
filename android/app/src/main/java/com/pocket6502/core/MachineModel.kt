package com.pocket6502.core

import com.pocket6502.input.KeyboardLayout

/** A machine the app runs, as the shared code sees it. The Apple machines are [AppleModel]. */
interface MachineModel {
    /** Kept in settings and saves. Unique within the app; never reused. */
    val storedId: Int
    /** "IIe Enhanced". */
    val label: String
    val speeds: MachineSpeeds
    /** Its drives, in the order the screens list them. */
    val slots: List<MediaSlot>
    val group: ModelGroup
    /** Its keyboard: models that share one share their profiles and word lists. */
    val keyboard: KeyboardLayout
}

/**
 * Models a game chooses between by the one last used: BOOT starts an Apple
 * II game on the II or IIe last used. [settingKey] keeps that model; null
 * for a group of one, which has nothing to remember. [badge] marks its
 * games' cards in the library ("IIgs"); null for the group a family's
 * games start on unless something says otherwise.
 */
class ModelGroup(val id: String, val settingKey: String?, val badge: String? = null)
