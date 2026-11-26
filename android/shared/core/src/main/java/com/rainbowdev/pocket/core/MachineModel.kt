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
    /** VIEW → VIDEO's colour modes; null when it has none, and VIEW leaves VIDEO out (the shaders work on every model). */
    val videoModes: VideoModes?
    /** A border round the screen, in the colour the program sets: VIEW → BORDER shows or hides it. */
    val hasBorder: Boolean
    /** Its engine can tell a load and run it flat out: SYS → FAST LOADING is for it ([Capabilities.fastLoading]). */
    val loadsFast: Boolean
    /** The sound card beside its own sound (SYS → AUDIO), or null. */
    val soundCard: SoundCard?
    /** Its control ports (SYS → CONTROL PORTS on the C64): what can be plugged into each; null when it has none to choose for. */
    val controlPorts: ControlPortHardware?
    /** What the app's mouse drives on it; null when it has nothing a mouse could drive. */
    val mouse: MouseHardware?
    /**
     * What its built-in game port takes beside the stick, always in (the
     * Apple's: its paddles, which the DIAL turns): none on a model whose
     * devices plug into [controlPorts].
     */
    val gamePortInputs: Set<PortInput> get() = emptySet()
    /** START A PROGRAM can start a program on it: not the original Apple II (its ROM waits at the Monitor) or the IIgs (DOS 3.3's start is AppleWin's). */
    val startsPrograms: Boolean
    /**
     * The name a game catalog gives it ("130XE"): models that differ only in
     * their [variant] share it, and a game the catalog says needs it starts on
     * the one of SYS's variant ([ModelCatalog.catalogModel]).
     */
    val catalogName: String get() = label

    /**
     * Its screen shows text as characters, so WORDS can read a word off it
     * where a finger taps the picture. Not on a machine that draws its text
     * as graphics: there, the picture's taps stay the machine's (its mouse).
     */
    val textOnScreen: Boolean get() = true
    /**
     * What sets models of one [catalogName] apart, opaque to shared code (a
     * TV standard, "PAL" or "NTSC"): the player's, kept when a game's catalog
     * picks the model. Empty when its catalog name is its own.
     */
    val variant: String get() = ""
}

/** One of VIEW → VIDEO's colour modes. */
interface VideoModeChoice {
    /** Kept in settings and saves, and given to the engine; unique among its [VideoModes]. */
    val index: Int
    /** "TV". */
    val label: String
}

/**
 * The colour modes VIEW → VIDEO offers on the models that share them, in
 * menu order, and the one they show before any is picked.
 *
 * Each set keeps its own pick ([settingKey]), as [MachineSpeeds] does: AMBER
 * on the Apple II doesn't change the C64's palette, and a game of one
 * machine doesn't forget the other's.
 */
class VideoModes(
    val choices: List<VideoModeChoice>,
    val default: VideoModeChoice,
    /** Where the pick is kept ([com.rainbowdev.pocket.core.settings.AppMachineSettingsStore]). */
    val settingKey: String
) {
    init {
        require(default in choices) { "${default.label} isn't one of the modes" }
        require(choices.distinctBy { it.index }.size == choices.size) { "two modes share an index" }
    }

    /** The mode kept or saved as [index], or null when none of these is. */
    fun of(index: Int): VideoModeChoice? = choices.firstOrNull { it.index == index }

    /** The mode kept as [stored], or [default] when nothing is kept or none of these is. */
    fun keptOrDefault(stored: Int?): VideoModeChoice = stored?.let(::of) ?: default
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
 * A line of computers the app runs, its models in one or more [ModelGroup]s:
 * the APPLE II (the II to the IIe Enhanced, and the IIgs), the COMMODORE 64.
 * SYS → MODEL remembers one model per family ([LastModels]), kept under
 * [settingKey]; null for a family of one model, which has nothing to remember.
 */
class ModelFamily(val id: String, val title: String, val settingKey: String?)

/**
 * Models one engine runs, of one [family] (the Apple II's II to IIe
 * Enhanced on AppleWin; its IIgs on KEGS). [title] heads its models' part of
 * a list that goes system by system (the ROM screen's "APPLE IIgs"). [tag]
 * names it on its games' cards in the library ("IIgs"). [runs] are the
 * other groups of its family whose software its models run too (the IIgs
 * runs the II-to-IIe's; they don't run its): where AUTO may start their games.
 */
class ModelGroup(
    val id: String,
    val title: String,
    val tag: String,
    val family: ModelFamily,
    val runs: Set<ModelGroup> = emptySet()
) {
    init {
        require(runs.all { it.family == family && it != this }) { "$id runs only other groups of its family" }
    }
}

/**
 * The model last used in each family, and what a game starts on from it
 * ([forGame]). Built from the app's [ModelCatalog] ([of]), so every family
 * has one of its own models.
 */
@ConsistentCopyVisibility
data class LastModels private constructor(
    private val byFamily: Map<ModelFamily, MachineModel>,
    private val groupDefaults: Map<ModelGroup, MachineModel>
) {
    /** The model last used in [family]: what its games start on when nothing else says. */
    fun forFamily(family: ModelFamily): MachineModel = byFamily.getValue(family)

    /**
     * The model a game starts on: its [own], chosen on its card (any of its
     * family's: the card checked that its drives take the disks); else AUTO
     * ([auto]).
     */
    fun forGame(groups: List<ModelGroup>, own: GameChoice<MachineModel>, catalog: MachineModel? = null): MachineModel =
        (own as? GameChoice.Own)?.value?.takeIf { it.group.family == groups.first().family } ?: auto(groups, catalog)

    /**
     * AUTO's model for a game, [groups] those that can start it (its own
     * first, then those of its family that run its software and take its
     * disks): the one its [catalog] names ([ModelCatalog.catalogModel]); else
     * its family's last used ([forFamily]); each only when it's of [groups].
     * Else its own group's default ([ModelCatalog.defaultOf]).
     */
    fun auto(groups: List<ModelGroup>, catalog: MachineModel? = null): MachineModel {
        val group = groups.first()
        fun fits(model: MachineModel?) = model?.takeIf { it.group in groups }
        return fits(catalog) ?: fits(forFamily(group.family)) ?: groupDefaults.getValue(group)
    }

    /** [model] is now its family's last used. */
    fun using(model: MachineModel): LastModels = copy(byFamily = byFamily + (model.group.family to model))

    companion object {
        /**
         * Each of [models]' families' model: the one kept for it ([kept]: a
         * stored id), else [current] if it's of the family, else its
         * default ([ModelCatalog.defaultOf]).
         */
        fun of(models: ModelCatalog, kept: (ModelFamily) -> Int?, current: Int?): LastModels =
            LastModels(
                models.families.associateWith { family ->
                    fun inFamily(id: Int?) = id?.let(models::byStoredId)?.takeIf { it.group.family == family }
                    inFamily(kept(family)) ?: inFamily(current) ?: models.defaultOf(family)
                },
                models.groups.associateWith(models::defaultOf)
            )
    }
}

/**
 * The app's inputs [this] model's devices take beside the sticks: the mouse
 * when it has one, its game port's, and its port devices' ([DeviceControls]).
 */
val MachineModel.deviceInputs: Set<PortInput>
    get() = setOfNotNull(PortInput.Mouse.takeIf { mouse != null }) + gamePortInputs + controlPorts?.devices.orEmpty().map { it.input }
