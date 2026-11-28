package com.rainbowdev.pocket.roms

import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.RomChoices
import com.rainbowdev.pocket.core.SlotId
import java.io.File
import java.security.MessageDigest

/**
 * A ROM a model starts from, or a file it needs beside them. It's found in
 * the player's ROM folder by its contents, whatever the file is called
 * ([match]), and kept in the app under [canonicalName], the name its
 * engine reads.
 */
data class RomSpec(
    val canonicalName: String,
    /** How a file is known to be it: an exact image, or what's inside. */
    val match: RomMatch,
    /** The models it's for: that need it, or run on it when it's there ([need]). */
    val models: Set<MachineModel>,
    /** What the ROM screen says it's for ("IIe ENHANCED"). */
    val usage: String,
    val kind: RomKind,
    /**
     * The firmware of the controller for one slot: needed only when that
     * slot has media in it. Null: needed whatever's in the drives.
     */
    val forSlot: SlotId? = null,
    /**
     * One of alternatives: a model needs only one ROM of its
     * [RomChoice.group] (the IIgs runs with ROM 01 or ROM 03). Several
     * ROMs of a model can be one choice, any of them enough (the XL's
     * Atari OS: rev 2 or rev 3).
     */
    val choice: RomChoice? = null,
    /** Built into bundled builds (AppleWin's own copy). */
    val bundled: Boolean = false,
    /** Whether its models start without it. */
    val need: RomNeed = RomNeed.Required,
    /** Where the player can get it, free, from its makers (ROM SETUP's GET); null for a machine's own ROM. */
    val download: RomDownload? = null
) {
    init {
        require(models.map { it.group }.distinct().size == 1) { "$canonicalName is for the models of one group" }
    }

    /** The most bytes a file of it has: an import reads no more. */
    val largestSize: Long get() = match.largestSize

    /** The group whose models need it: the system the ROM screen lists it under. */
    val group: ModelGroup get() = models.first().group
}

/** One file a ROM can be: its bytes' count and its SHA-256, in lower-case hex. */
data class RomImage(val size: Long, val sha256: String)

/** Where a file ROM SETUP can fetch comes from: its [site], as the player knows it ("whdload.de"), and the file's [url]. */
data class RomDownload(val site: String, val url: String)

/** How a file in the ROM folder is known to be a [RomSpec]. */
sealed interface RomMatch {
    /** The most bytes a file of it has. */
    val largestSize: Long

    /**
     * A chip's dump: one of these exact files. The same ROM can be dumped
     * more than one way (Kickstart 1.3's 256 KB stored twice over in 512 KB,
     * as many copies are), each image taken as it is.
     */
    data class Images(val images: List<RomImage>) : RomMatch {
        init {
            require(images.isNotEmpty()) { "a ROM has at least one image" }
        }

        override val largestSize: Long get() = images.maxOf { it.size }

        /** A file of [bytes] whose SHA-256 is [hash] is one of them. */
        fun has(bytes: Long, hash: String): Boolean = images.any { it.size == bytes && it.sha256 == hash }
    }

    /**
     * Software that changes with each release (a tool, not a chip's dump):
     * the file named as its [RomSpec.canonicalName] (any case), the name it
     * comes under, of at most [largestSize] bytes, that its family's
     * [recogniser] says is it (a version recent enough). Found by name, so
     * no other file is opened for it.
     */
    class Contents(override val largestSize: Long, val recogniser: RomRecogniser) : RomMatch

    companion object {
        /** A ROM with one image. */
        fun image(size: Long, sha256: String) = Images(listOf(RomImage(size, sha256)))
    }
}

/** A family's check of a file's contents ([RomMatch.Contents]): never throws, says why not. */
fun interface RomRecogniser {
    fun recognise(file: File): RomRecognition
}

/** What a [RomRecogniser] made of a file. */
sealed interface RomRecognition {
    /** It's the file, and [identity] says which ("WHDLOAD 20.1"). */
    data class Is(val identity: String) : RomRecognition

    /** It isn't, and [why], for ROM SETUP ("WHDLOAD 17.2: 18 OR LATER NEEDED"). */
    data class Not(val why: String) : RomRecognition
}

/** Whether a ROM's models need it ([RomSpec.need]). */
sealed interface RomNeed {
    /** Its models don't start without it. */
    data object Required : RomNeed

    /**
     * Its models start without it on [standIn], a free ROM built into their
     * engine ("ALTIRRA BASIC"); on it when it's there. When a game can
     * choose the stand-in over it ([RomSpec.choice]'s alternative), the
     * stand-in is that [choice] too, shown by its label ("ALTIRRAOS").
     */
    data class Optional(val standIn: String, val choice: RomChoice? = null) : RomNeed {
        /** A stand-in a game can choose: [choice], built into the engine. */
        constructor(choice: RomChoice) : this(choice.label, choice)
    }
}

/** Where a model's ROMs come from ([RomCatalog.originOf]): SYS → ROMS. */
enum class RomOrigin {
    /** The player's ROM folder. */
    USER_SUPPLIED,
    /** Its engine: it needs none, and the player has none of those it can use. */
    BUILT_IN
}

/** Where the ROM screen lists a ROM. */
enum class RomKind(val section: String) {
    MACHINE("MACHINE ROMS"),
    CHARACTER("CHARACTER ROMS"),
    FIRMWARE("CONTROLLER FIRMWARE"),
    /** Files the machine needs beside its ROMs for some games: tools, tables. */
    SUPPORT("SUPPORT FILES")
}

data class RomStatus(
    val spec: RomSpec,
    val state: RomValidationState,
    /** What a file found by its contents is ([RomRecognition.Is]), or why it isn't the file; null otherwise. */
    val identity: String? = null
) {
    /** The free ROM its models run on instead while it isn't there ([RomNeed.Optional]); null otherwise. */
    val standingIn: String? get() = (spec.need as? RomNeed.Optional)?.standIn?.takeIf { state == RomValidationState.MISSING }

    /**
     * Its models can start as it is: it's valid, built into a [bundledBuild],
     * or optional and not there (its stand-in runs). A wrong copy of an
     * optional ROM isn't: the player put it there to be used.
     */
    fun usable(bundledBuild: Boolean): Boolean =
        state == RomValidationState.VALID || (bundledBuild && spec.bundled) || standingIn != null
}

enum class RomValidationState {
    MISSING,
    INVALID_SIZE,
    INVALID_HASH,
    /** A file found by its contents ([RomMatch.Contents]) that its recogniser says isn't it. */
    INVALID_CONTENTS,
    VALID
}

/** The ROMs a family's models start from ([specs]), and which of them each model needs. */
class RomCatalog(val specs: List<RomSpec>) : RomChoices {
    private val byLowercaseName = specs.associateBy { it.canonicalName.lowercase() }

    fun find(name: String?): RomSpec? = name
        ?.lowercase()
        ?.let(byLowercaseName::get)

    /**
     * This catalogue's ROMs among [top] (a ROM folder's entries) and in its
     * subfolders: a chip's dump by its contents, whatever the file is called
     * (a file of one of a ROM's sizes is read for its SHA-256,
     * [RomMatch.Images.has]); software by its name, then its recogniser
     * ([RomMatch.Contents]), so no other file is opened for it. A file whose
     * storage doesn't say its size is copied into [scratch], up to the
     * biggest ROM's, to learn it. Read level by level, each folder's entries
     * in name order, so the copy nearest the top wins, the same one every
     * time. A subfolder or a file that can't be read is skipped, and said so.
     */
    fun <E : RomFolderEntry<E>> findIn(top: List<E>, scratch: File): RomSearch<E> {
        val found = mutableMapOf<String, E>()
        val byImage = specs.filter { it.match is RomMatch.Images }
        val byName = specs.filter { it.match is RomMatch.Contents }
        val sizes = byImage.flatMapTo(HashSet()) { spec -> (spec.match as RomMatch.Images).images.map { it.size } }
        val copy = File(scratch, ".rom-candidate")
        var complete = true
        var level = top.sortedBy { it.name?.lowercase() }
        while (level.isNotEmpty()) {
            val (files, folders) = level.partition { it.isFile }
            for (file in files) {
                val named = byName.firstOrNull { it.canonicalName !in found && it.canonicalName.equals(file.name, ignoreCase = true) }
                if (named != null) {
                    when (file.copyTo(copy, named.largestSize)) {
                        RomCopy.COPIED -> if (check(copy, named).state == RomValidationState.VALID) found[named.canonicalName] = file
                        RomCopy.TOO_BIG -> Unit
                        RomCopy.UNREADABLE -> complete = false
                    }
                    copy.delete()
                    continue
                }
                when (val read = imageOf(file, sizes, copy)) {
                    is ImageRead.Image -> byImage.firstOrNull { (it.match as RomMatch.Images).has(read.size, read.sha256) }
                        ?.let { found.putIfAbsent(it.canonicalName, file) }
                    ImageRead.NotARom -> Unit
                    ImageRead.Unreadable -> complete = false
                }
            }
            level = folders.flatMap { folder ->
                val entries = folder.entries()
                if (entries == null) complete = false
                entries.orEmpty().sortedBy { it.name?.lowercase() }
            }
        }
        return RomSearch(found, complete)
    }

    /** What [imageOf] learnt of a file. */
    private sealed interface ImageRead {
        data class Image(val size: Long, val sha256: String) : ImageRead
        /** No ROM's size: not read. */
        data object NotARom : ImageRead
        data object Unreadable : ImageRead
    }

    /** [file]'s size and hash when it's one of [sizes]; read through [copy] when its storage doesn't say its size. */
    private fun <E : RomFolderEntry<E>> imageOf(file: E, sizes: Set<Long>, copy: File): ImageRead {
        if (sizes.isEmpty()) return ImageRead.NotARom
        val size = file.size
        if (size != null) {
            if (size !in sizes) return ImageRead.NotARom
            return file.sha256()?.let { ImageRead.Image(size, it) } ?: ImageRead.Unreadable
        }
        return try {
            when (file.copyTo(copy, sizes.max())) {
                RomCopy.COPIED -> copy.length().let { if (it in sizes) ImageRead.Image(it, sha256(copy)) else ImageRead.NotARom }
                RomCopy.TOO_BIG -> ImageRead.NotARom
                RomCopy.UNREADABLE -> ImageRead.Unreadable
            }
        } finally {
            copy.delete()
        }
    }

    /** The ROMs that give [model] [choice], any one of them enough; none for a stand-in. */
    fun specsOf(choice: RomChoice, model: MachineModel): List<RomSpec> =
        specs.filter { model in it.models && it.choice == choice }

    /**
     * The ROMs [model] needs to start with media in the slots [withMedia].
     * Of a [RomChoice.group] any one will do, unless [choice] says which (a
     * game card's choice): then only that one, optional or not, as the game
     * asked for it; none when it's a stand-in, built in.
     */
    fun requiredFor(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice? = null): List<RomSpec> =
        specs.filter { spec ->
            val chosen = choice != null && spec.choice == choice
            model in spec.models && (spec.need == RomNeed.Required || chosen) &&
                (spec.forSlot == null || spec.forSlot in withMedia) &&
                (choice == null || spec.choice?.group != choice.group || chosen)
        }

    /** The slots whose media make [model] need firmware of their own. */
    fun firmwareSlots(model: MachineModel): Set<SlotId> =
        specs.filter { model in it.models }.mapNotNullTo(HashSet()) { it.forSlot }

    /** The alternatives a game of [group] can start on: its models', in AUTO's order (the catalog's). */
    override fun choicesFor(group: ModelGroup): List<RomChoice> = choicesAmong(specs.filter { it.group == group })

    override fun filesOf(choice: RomChoice, model: MachineModel): List<String> =
        specsOf(choice, model).map { it.canonicalName }

    /** The alternatives [model] can start on, in AUTO's order (empty for most models). */
    fun choicesFor(model: MachineModel): List<RomChoice> = choicesAmong(specs.filter { model in it.models })

    /** Of [model]'s alternatives, the one kept as [label] (in a save); null for none or one it doesn't have. */
    fun choice(model: MachineModel, label: String?): RomChoice? =
        label?.let { kept -> choicesFor(model).firstOrNull { it.label == kept } }

    /** The ROM [model] starts on when nothing chose one (AUTO): the first of its choices there for it in [statuses]. */
    fun autoChoice(model: MachineModel, statuses: List<RomStatus>): RomChoice? {
        val valid = validChoices(statuses, model)
        return choicesFor(model).firstOrNull { it in valid }
    }

    fun statuses(cacheDir: File): List<RomStatus> =
        specs.map { spec -> check(File(cacheDir, spec.canonicalName), spec) }

    /** The required ROMs that aren't valid; a group counts as there when one of it is valid. */
    fun missingFor(cacheDir: File, model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice? = null): List<RomStatus> =
        missingAmong(requiredFor(model, withMedia, choice).map { spec -> check(File(cacheDir, spec.canonicalName), spec) })

    /**
     * Whether [model] can start from floppies with the ROMs in [statuses]
     * (the ROM screen's list; a ROM not in it counts as missing) and, in a
     * [bundledBuild], the ones built in.
     */
    fun readyFor(model: MachineModel, statuses: List<RomStatus>, bundledBuild: Boolean): Boolean {
        val byName = statuses.associateBy { it.spec.canonicalName }
        return missingAmong(requiredFor(model, withMedia = emptySet()).map { spec ->
            if (bundledBuild && spec.bundled) RomStatus(spec, RomValidationState.VALID)
            else byName[spec.canonicalName] ?: RomStatus(spec, RomValidationState.MISSING)
        }).isEmpty()
    }

    /**
     * Where [model]'s ROMs come from with [statuses] (the ROM screen's): the
     * player's folder when it needs one, or has one of its optional ROMs
     * there; else its engine's own.
     */
    fun originOf(model: MachineModel, statuses: List<RomStatus>): RomOrigin {
        val valid = statuses.filter { it.state == RomValidationState.VALID }.map { it.spec }.toSet()
        val fromFolder = specs.any { spec -> model in spec.models && (spec.need == RomNeed.Required || spec in valid) }
        return if (fromFolder) RomOrigin.USER_SUPPLIED else RomOrigin.BUILT_IN
    }

    /**
     * Whether a [bundledBuild] has every ROM [model] can use with [withMedia]
     * built in, needed or optional, so it reads no ROM folder: a model whose
     * optional ROMs the player supplies reads one.
     */
    fun allBuiltIn(model: MachineModel, withMedia: Set<SlotId>, bundledBuild: Boolean): Boolean =
        bundledBuild && specs.filter { spec -> model in spec.models && (spec.forSlot == null || spec.forSlot in withMedia) }
            .all { it.bundled }

    /** Of the required ROMs [checked], the ones still missing (see [RomSpec.choice]). */
    fun missingAmong(checked: List<RomStatus>): List<RomStatus> {
        val groupsPresent = checked
            .filter { it.state == RomValidationState.VALID }
            .mapNotNull { it.spec.choice?.group }
            .toSet()
        return checked.filter {
            it.state != RomValidationState.VALID && it.spec.choice?.group !in groupsPresent
        }
    }

    companion object {
        /** [among]'s choices, in AUTO's order: those of files, in the catalog's order, then the stand-ins built in. */
        private fun choicesAmong(among: List<RomSpec>): List<RomChoice> =
            (among.mapNotNull { it.choice } + among.mapNotNull { it.standInChoice }).distinct()

        /** The stand-in a game can choose over this ROM; null when there's none. */
        private val RomSpec.standInChoice: RomChoice? get() = (need as? RomNeed.Optional)?.choice

        /**
         * The [RomChoice]s there for [model]: one of its ROMs with that choice
         * valid in [statuses] (the XL's own OS isn't the 400/800's), or a
         * stand-in, built in.
         */
        fun validChoices(statuses: List<RomStatus>, model: MachineModel): Set<RomChoice> {
            val its = statuses.filter { model in it.spec.models }
            return its.filter { it.state == RomValidationState.VALID }.mapNotNullTo(HashSet()) { it.spec.choice } +
                its.mapNotNull { it.spec.standInChoice }
        }

        fun validate(file: File, spec: RomSpec): RomValidationState = check(file, spec).state

        /** [file] checked as [spec]: whether it's there and is it, and for one found by its contents, which it is or why not. */
        fun check(file: File, spec: RomSpec): RomStatus {
            if (!file.isFile) return RomStatus(spec, RomValidationState.MISSING)
            return when (val match = spec.match) {
                is RomMatch.Images -> RomStatus(spec, when {
                    match.images.none { it.size == file.length() } -> RomValidationState.INVALID_SIZE
                    match.has(file.length(), sha256(file)) -> RomValidationState.VALID
                    else -> RomValidationState.INVALID_HASH
                })
                is RomMatch.Contents -> when {
                    file.length() > match.largestSize -> RomStatus(spec, RomValidationState.INVALID_SIZE)
                    else -> when (val recognition = match.recogniser.recognise(file)) {
                        is RomRecognition.Is -> RomStatus(spec, RomValidationState.VALID, recognition.identity)
                        is RomRecognition.Not -> RomStatus(spec, RomValidationState.INVALID_CONTENTS, recognition.why)
                    }
                }
            }
        }

        fun sha256(file: File): String = file.inputStream().use(::sha256)

        /** [input]'s SHA-256 in lower-case hex, read to its end. */
        fun sha256(input: java.io.InputStream): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
