package com.pocket6502.core

import com.pocket6502.disk.TwoImgHeader
import com.pocket6502.disk.library.DiskFile
import com.pocket6502.disk.library.FileType
import com.pocket6502.disk.library.GameRules
import com.pocket6502.disk.library.LibraryStore
import com.pocket6502.disk.library.ProgramReader
import com.pocket6502.disk.library.StartFile
import java.io.InputStream
import java.nio.channels.FileChannel

/**
 * Pocket6502's library ([GameRules]): IIgs games start on the IIgs, and
 * choose between its ROMs; every other game starts on the II / IIe. Its
 * [programs] are DOS 3.3's and ProDOS's ([DiskDirectory], [AutoStart]).
 */
object AppleLibrary {
    private val GROUPS = listOf(AppleModel.APPLE_II_GROUP, AppleModel.IIGS_GROUP)

    val rules: GameRules = object : GameRules {
        override fun groupNamed(machine: String) = AppleModel.IIGS_GROUP.takeIf { machine == "IIgs" }

        override fun group(id: String) = GROUPS.firstOrNull { it.id == id }

        override fun groupBySize(fileName: String, size: Long) =
            AppleModel.IIGS_GROUP.takeIf { IigsDisk.isThreeAndAHalf(fileName, size) }

        override fun groupByContents(fileName: String, channel: FileChannel) =
            AppleModel.IIGS_GROUP.takeIf { IigsDisk.hasIigsFiles(fileName, channel) }

        override fun romChoices(group: ModelGroup?): List<RomChoice> =
            AppleModel.entries.filter { it.group == (group ?: AppleModel.APPLE_II_GROUP) }
                .flatMap(AppleRoms.catalog::choicesFor)
                .distinct()

        override fun romFile(choice: RomChoice) = AppleRoms.catalog.specOf(choice).canonicalName

        /** START A PROGRAM is DOS 3.3's: the II / IIe's. */
        override fun startsPrograms(group: ModelGroup?) = group != AppleModel.IIGS_GROUP

        /** A `.2mg` whose header is written backwards ([TwoImgHeader.isBackwards]): no emulator starts it. */
        override fun startProblem(fileName: String, open: () -> InputStream): String? {
            val backwards = runCatching {
                val (name, start) = KegsDiskUnpack.start(fileName, TwoImgHeader.MAGIC_SIZE, open)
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

        override fun canRead(fileName: String) = DiskDirectory.canRead(fileName)

        /** DOS 3.3's files START A PROGRAM can start; ProDOS's are listed only. */
        override fun files(fileName: String, bytes: ByteArray): List<DiskFile>? =
            DiskDirectory.entries(fileName, bytes)?.map { e ->
                DiskFile(e.name, e.type?.takeIf { e.dos33 && AutoStart.canStart(it) }?.let(::dos33Type))
            }

        override fun suggestions(names: List<String>) = DiskDirectory.suggestionsFrom(names)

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

    /** DOS 3.3's one-letter type as the library keeps it. */
    private fun dos33Type(letter: Char) = FileType(letter.toString())

    /** The DOS 3.3 letter [FileType] holds; null for a token that isn't one. */
    private val FileType.dos33: Char? get() = token.singleOrNull()

    /** Folders' disk checks as 0.9.0 kept them: `"iigsChecks": {name: {"s": size, "iigs": true}}`. */
    val legacyChecks = LibraryStore.LegacyChecks { json ->
        val checks = json.optJSONObject("iigsChecks") ?: return@LegacyChecks emptyMap()
        checks.keys().asSequence().mapNotNull { name ->
            val c = checks.optJSONObject(name) ?: return@mapNotNull null
            val group = AppleModel.IIGS_GROUP.takeIf { c.optBoolean("iigs") }
            name to LibraryStore.GroupCheck(c.optLong("s", -1), group?.id)
        }.toMap()
    }
}
