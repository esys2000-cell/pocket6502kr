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

/** One line of the ROM screen's list, in the order [romListItems] gives: what the list draws, and where a ROM's row is. */
sealed interface RomListItem {
    /** Unique in the list: the list keeps each item's place by it. */
    val key: String

    /** A system's heading. */
    data class Heading(val group: ModelGroup) : RomListItem {
        override val key get() = group.id
    }

    /** A system's models, each READY or MISSING. */
    data class Models(val group: ModelGroup) : RomListItem {
        override val key get() = "${group.id}/models"
    }

    /** A kind of ROM's heading within a system. */
    data class Kind(val group: ModelGroup, val kind: RomKind) : RomListItem {
        override val key get() = "${group.id}/${kind.name}"
    }

    /** One ROM's row. */
    data class Row(val status: RomStatus) : RomListItem {
        override val key get() = status.spec.canonicalName
    }
}

/** [sections] as the list's lines: each system's heading, its models, then each kind's heading and its ROMs. */
fun romListItems(sections: List<RomSection>): List<RomListItem> = sections.flatMap { section ->
    listOf(RomListItem.Heading(section.group), RomListItem.Models(section.group)) +
        section.kinds.flatMap { kind -> listOf(RomListItem.Kind(section.group, kind.kind)) + kind.statuses.map(RomListItem::Row) }
}

/** Where the first of [names]' rows is in [items]; null when none is there. */
fun List<RomListItem>.firstRowOf(names: Collection<String>): Int? =
    indexOfFirst { it is RomListItem.Row && it.status.spec.canonicalName in names }.takeIf { it >= 0 }
