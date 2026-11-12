package com.rainbowdev.pocket.core

/** What [Engine.start] starts: a model, its media and settings. */
data class EngineStart(
    val model: MachineModel,
    /** The working copy in each slot that has media. */
    val media: Map<SlotId, String>,
    val romDirectory: String?,
    val settings: StartSettings,
    /** The slots whose media the user write-protected (inserting reads it from the file instead). */
    val protectedSlots: List<MediaSlot> = emptyList(),
    /** For the family's own engines only; shared code passes it through ([FamilyStart]). */
    val familyStart: FamilyStart? = null,
    /** The alternative ROM the model starts on (AUTO's when nothing chose); null for a model with none. */
    val romChoice: RomChoice? = null
)

/**
 * The settings a new machine starts with, so a change made while nothing
 * ran isn't lost ([MachineController.start] applies them before the first frame).
 */
data class StartSettings(
    /** VIEW → VIDEO's mode, one of the model's ([MachineModel.videoModes]); null for a model with none. */
    val videoMode: VideoModeChoice?,
    val speedPercent: Int,
    val speakerVolumePercent: Int,
    /** [SoundCardPort]'s volume, for an engine that has one. */
    val soundCardVolumePercent: Int,
    val audioMuted: Boolean,
    /**
     * The app's CAPS LOCK, given to every new machine: a new IIgs starts with its CAPS LOCK key up,
     * and programs that read the key ($C025) must see what the app shows.
     */
    val capsLock: Boolean = true,
    /** VIEW → BORDER ([Capabilities.border]). */
    val showBorder: Boolean = true,
    /** What's in the model's control ports; null on a model without ([ControlPortWiring]). */
    val controlPorts: ControlPorts? = null,
    /** SYS → FAST LOADING ([Capabilities.fastLoading]). */
    val fastLoading: FastLoading = FastLoading.DEFAULT
)

/**
 * Something a family's engines do at start that shared code doesn't know
 * of: the Apple's START A PROGRAM (`AppleStart`). Built by the family's
 * screens, read only by its engines; shared code passes it through.
 */
interface FamilyStart {
    /** What it starts, for "Starting …". */
    val title: String
}
