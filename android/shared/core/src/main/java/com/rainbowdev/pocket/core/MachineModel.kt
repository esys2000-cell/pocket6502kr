package com.rainbowdev.pocket.core

/** A machine the app runs, as the shared code sees it. The Apple machines are `AppleModel`. */
interface MachineModel {
    /** Kept in settings and saves. Unique within the app; never reused. */
    val storedId: Int
    /** "IIe Enhanced": in menus beside the family's other models. */
    val label: String
    /** "Apple IIe Enhanced": where it's named on its own, as on a saved session. */
    val fullName: String
    /** How the shared hints, notices and dialogs name it ("the Apple's screen"). */
    val terms: MachineTerms
    val speeds: MachineSpeeds
    /** Its drives, in the order the screens list them. */
    val slots: List<MediaSlot>
    /**
     * Its booting drives, in the order it starts them: a cold boot or RESET
     * starts the first that has a disk. Its own, as the screens' order isn't
     * it (a hard disk listed last can start first).
     */
    val bootOrder: List<MediaSlot>
    /** Its drives with a light on the drive pill. */
    val driveLights: List<MediaSlot> get() = slots.filter { it.hasLight }
    val group: ModelGroup
    /** Its keyboard: models that share one share their profiles and word lists. */
    val keyboard: KeyboardLayout
    /** VIEW → VIDEO's colour modes; empty when it has none (the shaders work on every model). */
    val videoModes: List<VideoModeChoice>
    /** A border round the screen, in the colour the program sets: VIEW → BORDER shows or hides it. */
    val hasBorder: Boolean
    /** The sound card beside its own sound (SYS → AUDIO), or null. */
    val soundCard: SoundCard?
    /** The joystick ports the stick can drive (SYS → JOYSTICK PORT); null when there's no choice. */
    val joystickPorts: JoystickPorts?
    /** What the app's mouse drives on it; null when it has nothing a mouse could drive. */
    val mouse: MouseHardware?
    /** START A PROGRAM can start a program on it: not the original Apple II (its ROM waits at the Monitor) or the IIgs (DOS 3.3's start is AppleWin's). */
    val startsPrograms: Boolean
}

/**
 * A machine's joystick ports, [count] of them numbered from 0 (PORT 1):
 * the stick drives [default] until the user picks another (the C64's
 * PORT 2, which most games read).
 */
class JoystickPorts(val count: Int, val default: Int) {
    init {
        require(count >= 2) { "a choice of ports is between two or more" }
        require(default in 0 until count) { "the default port is one of the ports" }
    }

    /** The port the stick drives: the one [picked], if it's one of these, else the default. */
    fun inUse(picked: Int?): Int = picked?.takeIf { it in 0 until count } ?: default

    /** The port besides [port], of two. */
    fun other(port: Int): Int {
        check(count == 2) { "only one of two ports has one other" }
        require(port in 0 until count) { "$port isn't one of the ports" }
        return 1 - port
    }
}

/** One of a model's devices for a joystick port ([MouseHardware.InPort], [PortDevices]). */
interface PortDeviceChoice {
    /** Kept in settings and saves, and given to the engine ([PluggedIn.device]). */
    val index: Int
    /** "1351 MOUSE". */
    val label: String
    /** The joysticks are off while it's in (the C64's paddles). */
    val sticksOff: Boolean
    /** What the strips' touchpads and mouse buttons read while it's in. */
    val controlNames: MouseControlNames
}

/** One of VIEW → VIDEO's colour modes. */
interface VideoModeChoice {
    /** Kept in settings and saves, and given to the engine. */
    val index: Int
    /** "TV". */
    val label: String
}

/**
 * A sound card a model has (the Apple's Mockingboard): [name] heads its
 * rows in SYS → AUDIO, [shortName] stands for it where there's little room
 * ("MB"). With a [switch] it's in only when switched on, from the next
 * power-on ([SoundCardSwitch]); without one it's always in.
 */
class SoundCard(val name: String, val shortName: String, val switch: Switch? = null) {
    /** How it's switched in: [warning] is what to know before switching it on. */
    class Switch(val warning: String)

    val switched: Boolean get() = switch != null
}

/**
 * Models a game chooses between by the one last used: BOOT starts an Apple
 * II game on the II or IIe last used. [title] heads its models' part of a
 * list that goes system by system (the ROM screen's "APPLE IIgs").
 * [settingKey] keeps that model; null for a group of one, which has nothing
 * to remember. [tag] names it on its games' cards in the library ("IIgs").
 */
class ModelGroup(val id: String, val title: String, val settingKey: String?, val tag: String)

/**
 * The model in use or last used in each of a family's groups: the machine
 * follows the game, so a game starts on its group's ([forGame]). Built from
 * the family's [ModelCatalog] ([of]), so every group has one of its own models.
 */
@ConsistentCopyVisibility
data class LastModels private constructor(private val byGroup: Map<ModelGroup, MachineModel>) {
    /** The model a game of [group] (one of the family's) starts on. */
    fun forGame(group: ModelGroup): MachineModel = byGroup.getValue(group)

    /** [model] (one of the family's) is now its group's. */
    fun using(model: MachineModel): LastModels = copy(byGroup = byGroup + (model.group to model))

    companion object {
        /**
         * Each of [models]' groups' model: the one kept for it ([kept]: a
         * stored id), else [current] if it's in the group, else the group's
         * default ([ModelCatalog.defaultOf]).
         */
        fun of(models: ModelCatalog, kept: (ModelGroup) -> Int?, current: Int?): LastModels =
            LastModels(models.groups.associateWith { group ->
                fun inGroup(id: Int?) = id?.let(models::byStoredId)?.takeIf { it.group == group }
                inGroup(kept(group)) ?: inGroup(current) ?: models.defaultOf(group)
            })
    }
}
