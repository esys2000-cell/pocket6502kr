package com.rainbowdev.pocket.ui

import androidx.compose.runtime.Composable
import com.rainbowdev.pocket.core.Engine
import com.rainbowdev.pocket.core.EngineSwitch
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.GameSlotStep
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.PowerOnFronts
import com.rainbowdev.pocket.core.StartStep
import com.rainbowdev.pocket.core.settings.FamilySettings
import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.family.FamilyOwners
import com.rainbowdev.pocket.family.FamilyMachines
import com.rainbowdev.pocket.family.FamilyScreens
import com.rainbowdev.pocket.family.FamilyWiring
import com.rainbowdev.pocket.family.MachineFamily
import com.rainbowdev.pocket.library.CombinedGameRules
import com.rainbowdev.pocket.library.FileMachines
import com.rainbowdev.pocket.library.GameRules
import com.rainbowdev.pocket.library.MachineReaders
import com.rainbowdev.pocket.library.ProgramReaders
import com.rainbowdev.pocket.library.SnapshotCodec
import com.rainbowdev.pocket.media.DiskChooser
import com.rainbowdev.pocket.roms.RomCatalog
import com.rainbowdev.pocket.saves.BookmarkCodec
import com.rainbowdev.pocket.words.BuiltInWordList
import com.rainbowdev.pocket.words.WordListCatalog

/**
 * The machines an app runs: its [families]' parts as one, built once by the
 * app's Application ([PocketApplication]) and passed down.
 *
 * - Every family's: the models, drives, ROMs, disk readers, word lists and
 *   game rules ([CombinedGameRules]); saves and library snapshots upgrade
 *   with every family's steps ([FormatUpgrade.combined]).
 * - A model's family's: its engine, its start steps, its drive rows and its
 *   keys before a start.
 * - The first family's, as the app's: the default model, the settings, the
 *   profile format and the picture before a machine runs.
 *
 * What two families would both claim (a model's stored id, a drive, a ROM,
 * a word list, a keyboard, a video mode, speed or model setting, a model
 * group) fails here, when the app starts.
 */
class AppMachines(val families: List<MachineFamily>) {
    init {
        require(families.isNotEmpty()) { "An app runs at least one family" }
    }

    private val first = families.first()

    /** Every family's models, each family keeping its own default (the Atari's 130XE). */
    val models = ModelCatalog.combined(families.map { it.machines.models }, first.machines.models.keyboards.profileFormat)

    /** SYS → MODEL's models, each family's under its maker, in the families' order. */
    val makers: List<MakerModels> = families.map { MakerModels(it.maker, it.machines.models.all) }

    /** Every drive any model has, as the drives keep them. */
    val slots: List<MediaSlot> = families.flatMap { it.machines.slots }

    /** The makers whose machines take [fileName], as SYS → MODEL heads them ("ATARI"), in the families' order. */
    fun makersTaking(fileName: String): List<String> =
        families.filter { family -> family.machines.slots.any { it.takes(fileName) } }.map { it.maker }

    val settings: FamilySettings get() = first.settings

    /** The first guess at a frame's size ([FamilyMachines.startFrame]). */
    val startFrame: FrameSize get() = first.machines.startFrame

    val roms = RomCatalog(families.flatMap { it.machines.roms.specs })

    val saves = BookmarkCodec(FormatUpgrade.combined(families.map { it.saveUpgrades }))

    /** Which machine each file is for: the families' rules and models (MEDIA_RECOGNITION_DESIGN.md). */
    val files = FileMachines(families.map { FileMachines.Family(it.library.games, it.machines.models) })

    val games: GameRules = CombinedGameRules(files)

    val programs = MachineReaders(families.map { MachineReaders.Family(it.machines.models.groups, ProgramReaders(it.library.programs)) })

    /** WORDS's lists of the machines' commands, family by family. */
    val wordLists: List<BuiltInWordList> = families.flatMap { it.wordLists }

    /** WORDS's book for each keyboard: English, then the lists of its family's machines only. */
    private val wordListCatalogs: Map<String, WordListCatalog> =
        families.flatMap { family -> family.machines.models.all.map { it.keyboard.id to WordListCatalog(family.wordLists) } }.toMap()

    /** The book [keyboard]'s machines show ([wordListCatalogs]). */
    fun wordListCatalog(keyboard: KeyboardLayout): WordListCatalog =
        wordListCatalogs[keyboard.id] ?: error("${keyboard.title} isn't one of the app's keyboards")

    val librarySnapshots = SnapshotCodec(FormatUpgrade.combined(families.map { it.library.snapshotUpgrades }))

    init {
        requireUnique("drive", slots.map { it.id })
        requireUnique("drive file prefix", slots.map { it.filePrefix })
        requireUnique("ROM", roms.specs.map { it.canonicalName.lowercase() })
        requireUnique("word list", wordLists.map { it.key })
        requireUnique("keyboard", models.all.map { it.keyboard }.distinct().map { it.id })
        requireUnique("video mode setting", models.all.mapNotNull { it.videoModes }.distinct().map { it.settingKey })
        requireUnique("speed setting", models.all.map { it.speeds }.distinct().map { it.settingKey })
        requireUnique("model setting", models.families.mapNotNull { it.settingKey })
        // A machine family's models are one line: SYS → MODEL remembers one of them.
        families.forEach { family ->
            require(family.machines.models.families.size == 1) {
                "A family's models are one line (one ModelFamily): ${family.machines.models.families.map { it.id }}"
            }
        }
        requireUnique("model family", families.map { it.machines.models.families.single().id })
    }

    /** The family [model] is one of. */
    fun familyOf(model: MachineModel): MachineFamily =
        families.firstOrNull { model in it.machines.models.all } ?: error("${model.fullName} isn't one of the app's models")

    /** A new engine for a screen: each family's own, made when one of its models is first asked about. */
    fun createEngine(): Engine {
        val engines = families.associateWith { family -> lazy { family.machines.createEngine() } }
        return EngineSwitch({ model -> engines.getValue(familyOf(model)).value }, engines.getValue(first).value)
    }

    /** Each model's keys before a start ([FamilyMachines.powerOnFronts]): its family's. */
    val powerOnFronts = PowerOnFronts { model, romDirectory -> familyOf(model).machines.powerOnFronts.read(model, romDirectory) }

    /** The families' own owners for a screen: each one's start steps for its own models, and its parts of the screens. */
    fun createOwners(wiring: FamilyWiring): FamilyOwners {
        val owners = families.associateWith { it.createOwners(wiring) }
        return FamilyOwners(
            startSteps = owners.flatMap { (family, own) -> own.startSteps.map { it.onlyOn(family.machines.models) } },
            screens = CombinedScreens({ model -> owners.getValue(familyOf(model)).screens }, owners.values.map { it.screens })
        )
    }

    private fun requireUnique(what: String, keys: List<Any>) {
        val repeated = keys.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        require(repeated.isEmpty()) { "More than one family has the $what $repeated" }
    }
}

/** This step, for [models] alone: another family's step mustn't claim them. */
internal fun StartStep.onlyOn(models: ModelCatalog): StartStep {
    val step = this
    return if (step is GameSlotStep) {
        object : GameSlotStep by step {
            override fun appliesTo(model: MachineModel) = model in models.all && step.appliesTo(model)
        }
    } else {
        object : StartStep by step {
            override fun appliesTo(model: MachineModel) = model in models.all && step.appliesTo(model)
        }
    }
}

/** The families' parts of the screens: a model's rows are its family's; every family's dialogs are there. */
private class CombinedScreens(
    private val screensOf: (MachineModel) -> FamilyScreens,
    private val all: List<FamilyScreens>
) : FamilyScreens {
    @Composable
    override fun DriveRows(model: MachineModel, disks: DiskChooser) = screensOf(model).DriveRows(model, disks)

    @Composable
    override fun Dialogs(disks: DiskChooser) = all.forEach { it.Dialogs(disks) }

    @Composable
    override fun dialogShowing(): Boolean = all.map { it.dialogShowing() }.any { it }
}

/** The models one maker made ([AppMachines.makers]): SYS → MODEL lists them under [maker]. */
class MakerModels(val maker: String, val models: List<MachineModel>)
