package com.pocket6502.core

import com.pocket6502.disk.library.GameRules
import com.pocket6502.disk.library.LibraryStore
import com.pocket6502.roms.RomChoice
import java.nio.channels.FileChannel

/**
 * Pocket6502's library ([GameRules]): IIgs games start on the IIgs, and
 * choose between its ROMs; every other game starts on the II / IIe.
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
                .flatMap { AppleRoms.catalog.choicesFor(it.nativeId) }
                .distinct()

        /** START A PROGRAM is DOS 3.3's: the II / IIe's. */
        override fun startsPrograms(group: ModelGroup?) = group != AppleModel.IIGS_GROUP
    }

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
