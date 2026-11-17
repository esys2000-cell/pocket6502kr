package com.pocket6502.apple.core

import com.pocket6502.apple.disk.TwoImgHeader
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.library.DiskFile
import com.rainbowdev.pocket.library.FileType
import com.rainbowdev.pocket.library.GameRules
import com.rainbowdev.pocket.library.ProgramReader
import com.rainbowdev.pocket.library.ProgramReaders
import com.rainbowdev.pocket.library.SnapshotCodec
import com.rainbowdev.pocket.library.StartFile
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.InputStream
import java.nio.channels.FileChannel

/**
 * Pocket6502's library ([GameRules]): IIgs games start on the IIgs, and
 * choose between its ROMs; every other game starts on the II / IIe. Its
 * one disk reader, [programs], reads DOS 3.3 and ProDOS ([DiskDirectory], [AutoStart]).
 */
object AppleLibrary {

    val rules: GameRules = object : GameRules {
        /** The Apple II games, then the IIgs games. */
        override val catalogAssets = listOf("disk_catalog.json", "iigs_catalog.json")
        override val naming = AsimovNaming.NAMING

        override fun groupNamed(machine: String) = AppleModel.IIGS_GROUP.takeIf { machine == "IIgs" }

        override fun group(id: String) = AppleModel.CATALOG.groups.firstOrNull { it.id == id }

        override fun groupBySize(fileName: String, size: Long) =
            AppleModel.IIGS_GROUP.takeIf { IigsDisk.isThreeAndAHalf(fileName, size) }

        override fun groupByContents(fileName: String, channel: FileChannel) =
            AppleModel.IIGS_GROUP.takeIf { IigsDisk.hasIigsFiles(fileName, channel) }

        override fun gamesGroupFor(fileName: String): ModelGroup = AppleModel.CATALOG.gamesGroup

        override fun romChoices(group: ModelGroup): List<RomChoice> =
            AppleModel.entries.filter { it.group == group }
                .flatMap(AppleRoms.catalog::choicesFor)
                .distinct()

        override fun romFile(choice: RomChoice) = AppleRoms.catalog.specOf(choice).canonicalName

        /** A `.2mg` whose header is written backwards ([TwoImgHeader.isBackwards]): no emulator starts it. */
        override fun startProblem(fileName: String, open: () -> InputStream): String? {
            val backwards = runCatching {
                val (name, start) = AppleFormats.UNPACK.start(fileName, TwoImgHeader.MAGIC_SIZE, open)
                TwoImgHeader.isBackwards(name, start)
            }.getOrDefault(false)
            return if (backwards) BACKWARDS_2MG else null
        }
    }

    private const val BACKWARDS_2MG = "This disk is damaged where it came from (its .2mg header is written " +
        "backwards), so it won't start. Download it again later: a fixed copy starts."

    val programs: ProgramReader = object : ProgramReader {
        override val maxBytes = DiskDirectory.MAX_FILE_BYTES
        override val maxNameLength = AutoStart.MAX_NAME
        override val formats = "DOS 3.3 / ProDOS"

        override val extensions = DiskDirectory.EXTENSIONS

        /** DOS 3.3's files START A PROGRAM can start; ProDOS's are listed only. */
        override fun files(fileName: String, bytes: ByteArray): List<DiskFile>? =
            DiskDirectory.entries(fileName, bytes)?.map { e ->
                DiskFile(e.name, e.type?.takeIf { e.dos33 }?.let(::dos33Type)?.takeIf(::canStart))
            }

        /** Every name, whatever its type: a ProDOS program START A PROGRAM can't start is still a title on the card. */
        override fun suggestions(files: List<DiskFile>) = DiskDirectory.suggestionsFrom(files.map { it.name })

        override fun canStart(type: FileType) = AutoStart.canStart(type.dos33)

        override fun typeLabel(type: FileType) = type.dos33?.let(AutoStart::typeLabel) ?: type.token

        override fun startNote(type: FileType): String? =
            if (type.dos33?.let(AutoStart::startsDirectly) != false) null
            else "Integer BASIC programs need Integer BASIC loaded first, and this Apple doesn't have it built in. " +
                "BOOT works only if the disk's own menu loads it."

        override fun start(file: StartFile, program: String) = AppleStart.Requested(AutoStart.Target(
            file.file,
            requireNotNull(file.type.dos33) { "${file.type.token} isn't a DOS 3.3 type: only this reader's files start" },
            program
        ))
    }

    /** The family's disk readers: DOS 3.3 and ProDOS share their disk images, so one reads both. */
    val readers = ProgramReaders(listOf(programs))

    /** DOS 3.3's one-letter type as the library keeps it. */
    private fun dos33Type(letter: Char) = FileType(letter.toString())

    /** The DOS 3.3 letter [FileType] holds; null for a token that isn't one. */
    private val FileType.dos33: Char? get() = token.singleOrNull()

    /**
     * 0 → 1. Folders' disk checks as 0.9.0 kept them,
     * `"iigsChecks": {name: {"s": size, "iigs": true}}`, become
     * `groupChecks`; a check the builds after it kept that way wins.
     */
    private val IigsChecksAsGroupChecks = FormatUpgrade(from = SnapshotCodec.UNVERSIONED) { snapshot ->
        val old = snapshot["iigsChecks"] as? JsonObject ?: return@FormatUpgrade snapshot
        val converted = old.mapNotNull { (name, check) ->
            val c = check as? JsonObject ?: return@mapNotNull null
            val size = (c["s"] as? JsonPrimitive)?.longOrNull ?: -1L
            val iigs = (c["iigs"] as? JsonPrimitive)?.booleanOrNull == true
            name to buildJsonObject {
                put("s", size)
                if (iigs) put("g", AppleModel.IIGS_GROUP.id)
            }
        }.toMap()
        val kept = snapshot["groupChecks"] as? JsonObject ?: JsonObject(emptyMap())
        JsonObject(snapshot - "iigsChecks" + ("groupChecks" to JsonObject(converted + kept)))
    }

    /** The steps that upgrade folders' snapshots: 0.9.0's IIgs checks read as group checks. */
    val snapshotUpgrades = listOf(IigsChecksAsGroupChecks)
}
