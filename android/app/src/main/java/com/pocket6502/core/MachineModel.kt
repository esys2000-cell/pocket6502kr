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
    /** VIEW → VIDEO's colour modes; empty when it has none (the shaders work on every model). */
    val videoModes: List<VideoModeChoice>
    /** A border round the screen, in the colour the program sets: VIEW → BORDER shows or hides it. */
    val hasBorder: Boolean
    /** The sound card beside its own sound (SYS → AUDIO), or null. */
    val soundCard: SoundCard?
    /** START A PROGRAM can start a program on it: not the original Apple II (its ROM waits at the Monitor) or the IIgs (DOS 3.3's start is AppleWin's). */
    val startsPrograms: Boolean
}

/** One of VIEW → VIDEO's colour modes. */
interface VideoModeChoice {
    /** Kept in settings and saves, and given to the engine. */
    val index: Int
    /** "TV". */
    val label: String
}

/**
 * A sound card a model has (the Apple's Mockingboard). [switched]: it's in
 * only when switched on, from the next power-on ([SoundCardSwitch]); else
 * it's always in.
 */
class SoundCard(val name: String, val switched: Boolean)

/**
 * Models a game chooses between by the one last used: BOOT starts an Apple
 * II game on the II or IIe last used. [settingKey] keeps that model; null
 * for a group of one, which has nothing to remember. [badge] marks its
 * games' cards in the library ("IIgs"); null for the group a family's
 * games start on unless something says otherwise.
 */
class ModelGroup(val id: String, val settingKey: String?, val badge: String? = null)

/**
 * The model in use or last used in each group: the machine follows the
 * game, so a game starts on its group's ([forGame]). [gamesGroup] is the
 * group a game starts on unless something says otherwise (a card with no
 * group).
 */
data class LastModels(private val gamesGroup: ModelGroup, private val byGroup: Map<ModelGroup, MachineModel>) {
    init {
        require(gamesGroup in byGroup) { "no model for ${gamesGroup.id}" }
        require(byGroup.all { (group, model) -> model.group == group }) { "a model outside its group" }
    }

    /** The model a game of [group] starts on. */
    fun forGame(group: ModelGroup?): MachineModel = byGroup[group ?: gamesGroup] ?: byGroup.getValue(gamesGroup)

    /** [model] is now its group's. */
    fun using(model: MachineModel): LastModels = copy(byGroup = byGroup + (model.group to model))
}
