package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.storage.FormatUpgrade
import com.rainbowdev.pocket.core.storage.StoredJson
import com.rainbowdev.pocket.core.storage.VersionedFormat
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.jsonObject

/**
 * A folder's [LibraryEdits] as its edits file keeps them, and back
 * ([VersionedFormat]). A newer app's file is read as far as this one
 * understands it, and never written over. A saved start its disk's reader
 * can't start is dropped ([MachineReaders.startingReader]).
 */
class EditsCodec(private val programs: MachineReaders) {
    private val format = VersionedFormat(
        StoredEdits.serializer(), CURRENT_VERSION,
        // Neither step converts anything: 1 added `titles`, 2 `starts`.
        listOf(FormatUpgrade.unchanged(0), FormatUpgrade.unchanged(1)),
        newer = VersionedFormat.Newer.ReadKnown,
        label = "library edits", unversioned = 0
    )

    fun encode(edits: LibraryEdits): String = format.encodeToString(StoredEdits.of(edits))

    /** Throws [IllegalArgumentException] for a file it can't read. */
    fun decode(text: String): LibraryEdits = format.decodeFromString(text).toEdits(programs)

    /** False for a file a newer app wrote ([VersionedFormat.mayWriteOver]). */
    fun mayWriteOver(text: String): Boolean = format.mayWriteOver(StoredJson.format.parseToJsonElement(text).jsonObject)

    companion object {
        /**
         * The edits file's format. 0 = no number (0.6.0 and before), the same
         * keys as 1 minus `titles`; 2 adds `starts` (START A PROGRAM). `boots`
         * (the disk BOOT starts, picked by the user) and `roms` (a game's ROM
         * label, the IIgs's "03" or "01") and `models` (a game's model, its
         * stored id) and `downloads` (the download a file came in) and
         * `machines` (a game's MACHINE, its group's id) came later
         * without a new number: older apps ignore them. Raise it, with an upgrade step, whenever a
         * key's meaning changes; a new key that older apps can ignore doesn't
         * need it.
         */
        const val CURRENT_VERSION = 2
    }
}

/** An edits file's JSON, key for key. */
@Serializable
private data class StoredEdits(
    val moves: Map<String, String> = emptyMap(),
    val asDisk: Map<String, String> = emptyMap(),
    val renames: Map<String, String> = emptyMap(),
    val cards: Map<String, String> = emptyMap(),
    /** File → the card of the download it came in. */
    val downloads: Map<String, String> = emptyMap(),
    val boots: Map<String, String> = emptyMap(),
    val roms: Map<String, String> = emptyMap(),
    val models: Map<String, Int> = emptyMap(),
    /** Card → the machine group chosen for it (MACHINE). */
    val machines: Map<String, String> = emptyMap(),
    /** Card → the programs it contains (the user's PROGRAMS list). */
    val titles: Map<String, List<String>> = emptyMap(),
    /** Card → program title → the file START A PROGRAM starts. */
    val starts: Map<String, Map<String, Start>> = emptyMap()
) {
    @Serializable
    data class Start(val disk: String = "", val file: String = "", val type: String = "")

    fun toEdits(programs: MachineReaders): LibraryEdits {
        val kept = starts.mapValues { (_, byTitle) ->
            byTitle.mapNotNull { (title, s) ->
                val type = s.type.ifEmpty { null }?.let(::FileType) ?: return@mapNotNull null
                val disk = s.disk.lowercase()
                val reader = programs.startingReader(disk, type) ?: return@mapNotNull null
                val file = s.file.take(reader.maxNameLength)
                if (file.isEmpty()) null else title to StartFile(disk, file, type)
            }.toMap()
        }
        val ids = renames.keys + titles.keys + kept.keys + boots.keys + roms.keys + models.keys + machines.keys
        val choices = ids.associateWith { id ->
            CardChoices(
                name = renames[id],
                programs = titles[id]?.let(LibraryEdits::cleanPrograms),
                starts = kept[id].orEmpty(),
                boot = boots[id]?.lowercase()?.ifEmpty { null },
                rom = roms[id],
                model = models[id],
                machine = machines[id]
            )
        }.filterValues { !it.isEmpty }
        return LibraryEdits(moves = moves, asDisk = asDisk, cards = cards, downloads = downloads, choices = choices)
    }

    companion object {
        /** [e] as the file keeps it: each choice in its own map by card, as every version has written them. */
        fun of(e: LibraryEdits): StoredEdits {
            fun <T> byCard(choice: (CardChoices) -> T?): Map<String, T> =
                e.choices.mapNotNull { (id, c) -> choice(c)?.let { id to it } }.toMap()
            return StoredEdits(
                moves = e.moves, asDisk = e.asDisk, cards = e.cards, downloads = e.downloads,
                renames = byCard { it.name },
                titles = byCard { it.programs },
                starts = byCard { c -> c.starts.takeIf { it.isNotEmpty() }?.mapValues { (_, f) -> Start(f.disk, f.file, f.type.token) } },
                boots = byCard { it.boot },
                roms = byCard { it.rom },
                models = byCard { it.model },
                machines = byCard { it.machine }
            )
        }
    }
}
