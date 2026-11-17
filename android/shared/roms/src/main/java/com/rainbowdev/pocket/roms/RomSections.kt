package com.rainbowdev.pocket.roms

import com.rainbowdev.pocket.core.ModelGroup

/** One system's ROMs on the ROM screen: [group]'s, kind by kind. */
class RomSection(val group: ModelGroup, val kinds: List<RomKindSection>)

/** The ROMs of one [kind] in a [RomSection], in the catalogue's order. */
class RomKindSection(val kind: RomKind, val statuses: List<RomStatus>)

/**
 * The ROM screen's list: [statuses] system by system in [groups]' order
 * (SYS → MODEL's), then kind by kind in [RomKind]'s order. A system or a
 * kind with no ROMs gets no section.
 */
fun romSections(groups: List<ModelGroup>, statuses: List<RomStatus>): List<RomSection> {
    require(statuses.all { it.spec.group in groups }) { "every ROM is for one of the groups listed" }
    return groups.mapNotNull { group ->
        val ofGroup = statuses.filter { it.spec.group == group }
        RomKind.entries
            .mapNotNull { kind -> ofGroup.filter { it.spec.kind == kind }.takeIf { it.isNotEmpty() }?.let { RomKindSection(kind, it) } }
            .takeIf { it.isNotEmpty() }
            ?.let { RomSection(group, it) }
    }
}
