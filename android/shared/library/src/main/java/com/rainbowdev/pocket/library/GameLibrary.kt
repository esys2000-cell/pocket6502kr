package com.rainbowdev.pocket.library

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.Packing
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.RomChoices
import com.rainbowdev.pocket.core.anyMayTake
import com.rainbowdev.pocket.core.anyTakes
import com.rainbowdev.pocket.media.DiskDocument
import com.rainbowdev.pocket.media.DiskFolder
import com.rainbowdev.pocket.media.DiskPlace
import com.rainbowdev.pocket.media.DiskUnpack
import com.rainbowdev.pocket.media.DocumentDiskFolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The game grid's data for the folder being browsed (DISK_BROWSER_DESIGN.md
 * section 9): cards are built only when the user taps BUILD; later opens
 * show the saved cards at once and make one cheap check of whether the
 * folder changed, offering UPDATE. Compose state; touch it on the main thread.
 */
class GameLibrary(
    private val context: Context,
    private val scope: CoroutineScope,
    /** The family's: which machine a game starts on, and its ROM choices. */
    val rules: GameRules,
    /** The ROMs a game can be started on (the IIgs's, the Atari's OS): its page's ROM row. */
    val roms: RomChoices,
    /** The models a game can be started on: its page's MODEL row, its group's. */
    val models: ModelCatalog,
    /** The family's slots: where BOOT puts each card's disk ([LibraryGame.bootKind]). */
    private val slots: List<MediaSlot>,
    /** Every machine's disk readers: a game's are its own machine's ([MachineReaders.of]; PROGRAMS ON DISK, START A PROGRAM). */
    val programs: MachineReaders,
    private val store: LibraryStore
) {

    enum class Status { NO_FOLDER, NOT_BUILT, BUILDING, READY }

    /** Reads which disk a zip holds: the first an app's drive takes. */
    private val unpack = DiskUnpack(slots.flatMapTo(HashSet()) { it.formats })

    /** A disk file of the folder, as listed. */
    data class FileRef(val name: String, val uri: Uri)

    /** A subfolder of the folder. */
    data class SubFolder(val name: String, val documentId: String)

    var status by mutableStateOf(Status.NO_FOLDER); private set
    /** The folder asked for ([open]); its cards show once they're ready. */
    var folder by mutableStateOf<DiskPlace?>(null); private set
    /**
     * The folder on screen: [games], [subfolders], [files], [status] and the
     * banners are all its, set together ([showBuilt], [showUnbuilt]). It
     * lags [folder] while that one loads, so the screen never mixes two.
     */
    var shownFolder by mutableStateOf<DiskPlace?>(null); private set

    /**
     * The folder the cards act on: the one shown, once it's the one asked
     * for. While another loads (a moment) a tap on the cards does nothing,
     * rather than change the wrong folder.
     */
    private val settledFolder: DiskPlace? get() = folder?.takeIf { it == shownFolder }

    /**
     * Mid-game, the browser starts on the running game's page (section 4a):
     * once per opening of the browser, for the folder it opened on. Kept here,
     * not in the grid, so switching LIST → GRID doesn't open the page again.
     */
    var runningGamePageFor: DiskPlace? = null; private set

    /** Call when the disk browser opens. */
    fun browserOpened() {
        runningGamePageFor = folder
    }

    /** True once, for the folder the browser opened on; then false until it opens again. */
    fun takeRunningGamePage(forFolder: DiskPlace?): Boolean {
        if (forFolder == null || forFolder != runningGamePageFor) {
            runningGamePageFor = null
            return false
        }
        runningGamePageFor = null
        return true
    }
    var games by mutableStateOf<List<LibraryGame>>(emptyList()); private set
    var subfolders by mutableStateOf<List<SubFolder>>(emptyList()); private set
    var files by mutableStateOf<Map<String, FileRef>>(emptyMap()); private set
    /** [rules] for the folder's [files]: a zip is the family's of the disk inside ([LibraryStore.Snapshot.rules]). */
    var folderRules by mutableStateOf(rules); private set
    /** True when the cheap check says the folder changed since the cards were built. */
    var folderChanged by mutableStateOf(false); private set

    /** A disk of this folder couldn't be opened: offer UPDATE, as for any outside change. */
    fun noteMissingDisk() {
        if (status == Status.READY) folderChanged = true
    }
    /** Disks read so far while building, and how many there are. */
    var progress by mutableStateOf(0 to 0); private set
    /** For the BUILD banner: how many files the folder has, once known. */
    var fileCountHint by mutableStateOf<Int?>(null); private set
    /** Disks of other built folders, by lower-case name. */
    var elsewhere by mutableStateOf<Map<String, Elsewhere>>(emptyMap()); private set

    /** [where] reads after "in": `folder "More"` or `your main disk folder`. */
    data class Elsewhere(val where: String, val uri: Uri, val path: List<String>)

    private var catalog: DiskCatalog? = null
    private var edits = LibraryEdits()
    private var job: Job? = null

    init {
        // Under the lock: never deletes the temp file of a save in progress.
        scope.launch(Dispatchers.IO) { store.writes.withLock { store.deleteLeftoverTemps() } }
    }

    private suspend fun catalog(): DiskCatalog =
        catalog ?: withContext(Dispatchers.IO) { DiskCatalog.load(context, rules.catalogAssets) }.also { catalog = it }

    /**
     * When each card's picture was last set or cleared (game id → time), so
     * only that card reloads it. Empty until a picture changes.
     */
    var pictureStamps by mutableStateOf<Map<String, Long>>(emptyMap()); private set

    fun pictureStamp(game: LibraryGame): Long = pictureStamps[game.id] ?: 0L

    private fun touchPicture(gameId: String) {
        pictureStamps = pictureStamps + (gameId to System.currentTimeMillis())
    }

    /** The picture file for [game] in the folder being browsed (it may not exist). */
    fun pictureFile(game: LibraryGame): java.io.File? =
        shownFolder?.let { store.pictureFile(it.libraryKey, game.id) }

    /** The ids of a folder's cards, from its [snapshot] and [edits]: whose pictures go with the folder. */
    suspend fun cardIds(snapshot: LibraryStore.Snapshot, edits: LibraryEdits): List<String> {
        val cat = catalog()
        return withContext(Dispatchers.Default) {
            cards(snapshot, cat, edits).map { it.id }
        }
    }

    fun clearPicture(game: LibraryGame) {
        val file = pictureFile(game) ?: return
        scope.launch {
            withContext(Dispatchers.IO) { file.delete() }
            touchPicture(game.id)
        }
    }

    /**
     * SET AS PICTURE: finds the card of the disk at [diskPath] in [disks];
     * [save] writes the picture to the given file. Returns the message to show.
     */
    suspend fun setPicture(disks: DiskFolder, diskPath: String, save: suspend (java.io.File) -> Boolean): String {
        // Mid-game the browser is closed: load the catalog just for this, without keeping it.
        val cat = catalog ?: withContext(Dispatchers.IO) { DiskCatalog.load(context, rules.catalogAssets) }
        val lookup = withContext(Dispatchers.IO) { GamePictures.find(disks, diskPath, cat, store, rules, roms, models, slots) }
        return when (lookup) {
            is GamePictures.Lookup.Problem -> lookup.message
            is GamePictures.Lookup.Found -> {
                val target = lookup.target
                // A home-made card gets its saved id first, so the picture
                // stays with it when files are added or renamed.
                var id = target.game.id
                if (GameGrouper.needsPin(id)) {
                    editFolder(target.folderKey) { e -> pinned(e, target.game, target.folderKey).also { id = it.second }.first }
                }
                val file = store.pictureFile(target.folderKey, id)
                if (save(file)) {
                    touchPicture(id)
                    "Picture set for ${target.title}"
                } else "Couldn't take the picture"
            }
        }
    }

    /** Lets go of the catalog (a few MB) when the browser closes. */
    fun release() {
        catalog = null
    }

    /** Opens [newFolder]: shows its saved cards, or the BUILD banner if it has none. */
    fun open(newFolder: DiskPlace?) {
        job?.cancel()
        folder = newFolder
        if (newFolder == null) {
            showUnbuilt(null, Status.NO_FOLDER, LibraryEdits(), emptyList(), fileCount = null)
            return
        }
        // The folder on screen stays, whole, until this one's cards are ready.
        job = scope.launch {
            val snapshot = withContext(Dispatchers.IO) { store.snapshot(newFolder.libraryKey) }
            val folderEdits = withContext(Dispatchers.IO) { store.edits(newFolder.libraryKey) }
            if (snapshot == null) {
                // Subfolders are still shown, so the user can go into one.
                val entries = withContext(Dispatchers.IO) {
                    newFolder.disks.list(newFolder.documentId)
                }.orEmpty()
                if (folder != newFolder) return@launch
                showUnbuilt(
                    newFolder, Status.NOT_BUILT, folderEdits,
                    entries.filter { it.isDirectory }.map { SubFolder(it.name, it.documentId) }.sortedBy { it.name.lowercase() },
                    fileCount = entries.count { !it.isDirectory && slots.anyMayTake(it.name) }
                )
                return@launch
            }
            val built = withContext(Dispatchers.Default) { cards(snapshot, catalog(), folderEdits) }
            showBuilt(newFolder, snapshot, built, folderEdits, Status.READY)
            loadElsewhere(newFolder)
            val modified = withContext(Dispatchers.IO) {
                newFolder.disks.lastModified(newFolder.documentId)
            }
            if (folder == newFolder && modified != 0L && snapshot.folderModified != 0L &&
                modified != snapshot.folderModified
            ) {
                folderChanged = true
            }
            if (snapshot.missesSizes) fillMissingSizes(newFolder)
        }
    }

    /**
     * Gives the disks of [target]'s saved list that have no size theirs, from
     * one listing of the folder (BUILD's), and rebuilds the cards: disks whose
     * size says their machine (3.5" IIgs disks) get their badge without an
     * UPDATE. The sizes' one use is [LibraryStore.Snapshot.diskGroups].
     */
    private suspend fun fillMissingSizes(target: DiskPlace) {
        val listed = withContext(Dispatchers.IO) {
            target.disks.list(target.documentId)
        }?.filter { !it.isDirectory }?.associate { it.name to it.size } ?: return
        val updated = withContext(Dispatchers.IO) {
            store.writes.withLock {
                store.snapshot(target.libraryKey)?.withListedSizes(listed)?.also { store.saveSnapshot(target.libraryKey, it) }
            }
        } ?: return
        remakeCards(target, updated)
    }

    /** BUILD, UPDATE and REFRESH: list the folder and make its cards. */
    fun build() {
        val target = settledFolder ?: return
        job?.cancel()
        job = scope.launch {
            status = Status.BUILDING
            folderChanged = false
            progress = 0 to (fileCountHint ?: 0)
            val entries = withContext(Dispatchers.IO) {
                target.disks.list(target.documentId)
            }
            if (entries == null) {
                status = if (games.isEmpty()) Status.NOT_BUILT else Status.READY
                return@launch
            }
            val modified = withContext(Dispatchers.IO) {
                target.disks.lastModified(target.documentId)
            }
            val before = withContext(Dispatchers.IO) { store.snapshot(target.libraryKey) }
            val listed = entries.filter { !it.isDirectory }
            val zipDisks = withContext(Dispatchers.IO) { zipDisks(target, listed.filter { Packing.isZip(it.name) }, before) }
            val disks = listed.filter { slots.anyTakes(it.name) || it.name in zipDisks }
            val sizes = disks.associate { it.name to it.size }
            val snapshot = LibraryStore.Snapshot(
                files = disks.map { it.name to it.documentId },
                folders = entries.filter { it.isDirectory }.map { it.name to it.documentId },
                folderModified = modified,
                builtAt = System.currentTimeMillis(),
                treeUri = target.disks.treeUri,
                path = target.path,
                sizes = sizes,
                groupChecks = before?.checksStillValid(sizes).orEmpty(),
                zipDisks = zipDisks
            )
            progress = 0 to disks.size
            val cat = catalog()
            val diskGroups = snapshot.diskGroups(rules)
            // Cards appear as they're ready: group in slices, growing the shown list.
            val names = disks.map { it.name }
            val slice = 400
            var done = 0
            while (done < names.size && folder == target) {
                done = minOf(names.size, done + slice)
                val partial = withContext(Dispatchers.Default) { cards(snapshot, cat, edits, names.take(done), diskGroups) }
                showBuilt(target, snapshot, partial, edits, Status.BUILDING)
                progress = done to names.size
            }
            if (folder != target) return@launch
            withContext(Dispatchers.IO) { store.writes.withLock { store.saveSnapshot(target.libraryKey, snapshot) } }
            status = Status.READY
            loadElsewhere(target)
        }
    }

    /**
     * The disk inside each of the folder's [zips] that an app's drive takes
     * ([DiskUnpack.diskIn]), by zip name: as [before] (the last listing) read
     * it while the zip's size is the same, else read now. A zip holding none,
     * or that can't be read, isn't a game file.
     */
    private fun zipDisks(target: DiskPlace, zips: List<DiskDocument>, before: LibraryStore.Snapshot?): Map<String, String> =
        zips.mapNotNull { zip ->
            val disk = before?.zipDiskAt(zip.name, zip.size) ?: runCatching {
                unpack.diskIn(zip.name) {
                    context.contentResolver.openInputStream(Uri.parse(target.disks.uri(zip.documentId)))
                        ?: throw java.io.IOException("Can't open ${zip.name}")
                }
            }.getOrNull()
            disk?.let { zip.name to it }
        }.toMap()

    /**
     * The online library just saved [added] (name, document id) into this
     * folder: add them without an UPDATE, all in one save (a zip's disks
     * arrive together).
     */
    fun addDownloaded(added: List<Pair<String, String>>) {
        val target = settledFolder ?: return
        // A zip waits for UPDATE, which reads the disk inside.
        val disks = added.filter { (name, _) -> slots.anyTakes(name) }
        if (status != Status.READY || disks.isEmpty()) return
        scope.launch {
            val updated = store.writes.withLock {
                val snapshot = withContext(Dispatchers.IO) { store.snapshot(target.libraryKey) } ?: return@launch
                val have = snapshot.files.mapTo(HashSet()) { it.first }
                val new = disks.filter { (name, _) -> name !in have }.distinctBy { it.first }
                if (new.isEmpty()) return@launch
                val updated = snapshot.copy(
                    files = snapshot.files + new,
                    folderModified = withContext(Dispatchers.IO) {
                        target.disks.lastModified(target.documentId)
                    }
                )
                withContext(Dispatchers.IO) { store.saveSnapshot(target.libraryKey, updated) }
                updated
            }
            remakeCards(target, updated)
        }
    }

    /**
     * A download's [saved] files share a card from now on
     * ([LibraryEdits.downloads]): one game whose names the catalog can't
     * place stays one card.
     */
    fun recordDownload(saved: DownloadSaved) {
        if (!saved.sharesACard) return
        val card = GameGrouper.newCardId()
        // Undispatched: the open folder's edits change at once, before its new disks' cards are added.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { editFolder(saved.folder.libraryKey) { it.withDownload(saved, card) } }
    }

    fun rename(game: LibraryGame, title: String?) {
        val key = settledFolder?.libraryKey ?: return
        edit { e0 ->
            val (e, id) = pinned(e0, game, key)
            val renames = e.renames.toMutableMap()
            if (title.isNullOrBlank()) renames.remove(id) else renames[id] = title.trim()
            e.copy(renames = renames)
        }
    }

    /**
     * PROGRAMS ON DISK: [programs] is the user's list (one program or none makes
     * it a single title); null brings back the catalog's list.
     */
    fun setPrograms(game: LibraryGame, programs: List<String>?, starts: Map<String, StartFile> = starts(game)) {
        val key = settledFolder?.libraryKey ?: return
        edit { e0 ->
            val (e, id) = pinned(e0, game, key)
            val clean = programs?.let(LibraryEdits::cleanPrograms)
            // A start belongs to a title on the card: the user's list, else the catalog's.
            val kept = (clean ?: catalogPrograms(game)).toSet()
            val keptStarts = starts.filterKeys { it in kept }
            e.copy(
                programs = if (clean == null) e.programs - id else e.programs + (id to clean),
                starts = if (keptStarts.isEmpty()) e.starts - id else e.starts + (id to keptStarts)
            )
        }
    }

    /** START A PROGRAM: the files saved for [game]'s programs (program → file). */
    fun starts(game: LibraryGame): Map<String, StartFile> = edits.starts[game.id].orEmpty()

    /**
     * Makes [fileName] the disk BOOT starts for [game] (★ BOOT on its row, or
     * the answer when BOOT asked). The disk BOOT starts anyway keeps no edit.
     */
    fun setBoot(game: LibraryGame, fileName: String) {
        val key = settledFolder?.libraryKey ?: return
        val pick = game.bootPick(fileName)
        edit { e0 ->
            val (e, id) = pinned(e0, game, key)
            if (pick == null) e.copy(boots = e.boots - id)
            else e.copy(boots = e.boots + (id to pick.lowercase()))
        }
    }

    /** ROM on a game's page: the ROM BOOT starts [game] on from now on, or AUTO (no edit kept). */
    fun setRomChoice(game: LibraryGame, rom: GameChoice<RomChoice>) {
        val key = settledFolder?.libraryKey ?: return
        val choices = roms.choicesFor(game.group)
        if (choices.isEmpty() || (rom is GameChoice.Own && rom.value !in choices)) return
        edit { e0 ->
            val (e, id) = pinned(e0, game, key)
            e.copy(roms = when (rom) {
                GameChoice.Default -> e.roms - id
                is GameChoice.Own -> e.roms + (id to rom.value.label)
            })
        }
    }

    /** MODEL on a game's page: the model BOOT starts [game] on from now on, one of its group's, or SYS (no edit kept). */
    fun setModel(game: LibraryGame, model: GameChoice<MachineModel>) {
        val key = settledFolder?.libraryKey ?: return
        if (model is GameChoice.Own && model.value !in models.modelsOf(game.group)) return
        edit { e0 ->
            val (e, id) = pinned(e0, game, key)
            e.copy(models = when (model) {
                GameChoice.Default -> e.models - id
                is GameChoice.Own -> e.models + (id to model.value.storedId)
            })
        }
    }

    /** The catalog's programs for [game]'s disk: saving the same list keeps no edit. */
    fun catalogPrograms(game: LibraryGame): List<String> =
        catalog?.games?.get(game.id)?.contains.orEmpty()

    /** The folder's file [fileName], for reading the disk (PROGRAMS ON DISK). */
    fun fileUri(fileName: String): Uri? = files[fileName]?.uri

    /**
     * The files on the folder's disk [fileName], one of [game]'s (PROGRAMS ON
     * DISK, START A PROGRAM), as its own machine reads them; null when it
     * can't. Slow: call off the main thread. At most its reader's
     * [ProgramReader.maxBytes] are read, so a hard disk never is.
     */
    fun readFiles(game: LibraryGame, fileName: String): List<DiskFile>? {
        val reader = programs.of(game.group).forDisk(fileName) ?: return null
        val uri = fileUri(fileName) ?: return null
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(64 * 1024)
                val limit = reader.maxBytes + 1
                while (out.size() < limit) {
                    val n = input.read(buf, 0, minOf(buf.size, limit - out.size()))
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
                val bytes = out.toByteArray()
                if (bytes.size > reader.maxBytes) null else reader.files(fileName, bytes)
            }
        }.getOrNull()
    }

    /**
     * MOVE TO TITLE… of [fileName] from the card [from] to [to]; null makes a
     * new card of the disk alone. Home-made cards on both ends get a saved
     * id first, so the move doesn't change which card is which.
     */
    fun move(fileName: String, from: LibraryGame, to: LibraryGame?, asCatalogDisk: String? = null) {
        val folderKey = settledFolder?.libraryKey ?: return
        edit { e0 ->
            var e = pinned(e0, from, folderKey).first
            val toId = if (to == null) GameGrouper.newCardId() else pinned(e, to, folderKey).also { e = it.first }.second
            val key = fileName.lowercase()
            val asDisk = e.asDisk.toMutableMap()
            if (asCatalogDisk != null) asDisk[key] = asCatalogDisk.lowercase() else asDisk.remove(key)
            e.copy(moves = e.moves + (key to toId), asDisk = asDisk, cards = e.cards - key)
        }
    }

    /** Old card id → its saved id, so an open game page follows its card when it gets one. */
    private var pinnedIds by mutableStateOf<Map<String, String>>(emptyMap())

    /** The id [id] goes by now. */
    fun currentId(id: String): String = pinnedIds[id] ?: id

    /** [LibraryEdits.pin], plus moving the card's picture over to its new id. */
    private fun pinned(e: LibraryEdits, game: LibraryGame, folderKey: String): Pair<LibraryEdits, String> {
        val (out, id) = e.pin(game)
        if (id != game.id) {
            pinnedIds = pinnedIds + (game.id to id)
            val old = store.pictureFile(folderKey, game.id)
            if (old.exists()) old.renameTo(store.pictureFile(folderKey, id))
            touchPicture(id)
        }
        return out to id
    }

    /** True if MOVE TO TITLE… was used on [fileName] in this folder. */
    fun isMoved(fileName: String): Boolean = edits.isMoved(fileName)

    /** PUT BACK: undoes MOVE TO TITLE… for [fileName]. */
    fun putBack(fileName: String) = edit { it.withoutMove(fileName) }

    /**
     * Changes the edits of the folder [folderKey], open or not: the open
     * one's through [edit], so its cards follow; another's read, changed and
     * written under the store's lock, so no other change is lost between.
     * [change] runs on the caller's thread.
     */
    private suspend fun editFolder(folderKey: String, change: (LibraryEdits) -> LibraryEdits) {
        if (settledFolder?.libraryKey == folderKey) {
            edit(change)
            return
        }
        store.writes.withLock {
            val before = withContext(Dispatchers.IO) { store.edits(folderKey) }
            val after = change(before)
            withContext(Dispatchers.IO) { store.saveEdits(folderKey, after) }
        }
    }

    private fun edit(change: (LibraryEdits) -> LibraryEdits) {
        val target = settledFolder ?: return
        edits = change(edits)
        val saved = edits
        scope.launch {
            withContext(Dispatchers.IO) { store.writes.withLock { store.saveEdits(target.libraryKey, saved) } }
            val snapshot = withContext(Dispatchers.IO) { store.snapshot(target.libraryKey) } ?: return@launch
            remakeCards(target, snapshot)
        }
    }

    /**
     * The cards of [target] made again from its [snapshot] after a change (an
     * edit, a download, a check), if it's still the settled folder on screen.
     */
    private suspend fun remakeCards(target: DiskPlace, snapshot: LibraryStore.Snapshot) {
        if (settledFolder != target) return
        val cat = catalog()
        val built = withContext(Dispatchers.Default) {
            cards(snapshot, cat, edits)
        }
        // Its status stays (BUILD may be under way); not if another folder was asked for meanwhile.
        if (settledFolder == target) showBuilt(target, snapshot, built, edits, status)
    }

    /** The cards of [names], the [snapshot]'s files or (BUILD showing them as it goes) the first of them. */
    private fun cards(
        snapshot: LibraryStore.Snapshot,
        cat: DiskCatalog,
        edits: LibraryEdits,
        names: List<String> = snapshot.files.map { it.first },
        diskGroups: Map<String, ModelGroup> = snapshot.diskGroups(rules)
    ): List<LibraryGame> = GameGrouper.build(names, cat, rules, roms, models, slots, edits, diskGroups, snapshot.diskNames)

    /**
     * The model group [game] starts on. For a card whose group isn't sure
     * ([LibraryGame.groupSure]), first checks each of its disks not checked yet
     * ([GameRules.groupByContents]), remembers the answers in the folder's
     * snapshot, and rebuilds the cards when one turned out to have a group.
     * Called when the card's page opens and before BOOT. The answer is the
     * snapshot's, so it's the same when the other call did the checking,
     * and the cards are rebuilt then too if they don't show it yet.
     */
    suspend fun groupOf(game: LibraryGame): ModelGroup {
        if (game.groupSure) return game.group
        val target = settledFolder ?: return game.group
        val names = game.presentDisks.map { it.fileName }
        val snapshot = withContext(Dispatchers.IO) {
            store.writes.withLock {
                val snapshot = store.snapshot(target.libraryKey) ?: return@withLock null
                val looked = names.filter { snapshot.needsGroupCheck(it, rules) }
                    .mapNotNull { name -> lookAt(name, snapshot.rules(rules))?.let { name to it } }.toMap()
                if (looked.isEmpty()) return@withLock snapshot
                val updated = snapshot.copy(
                    // statSize is -1 when the storage doesn't say: no size kept then.
                    sizes = snapshot.sizes + looked.mapValues { it.value.size }.filterValues { it > 0 },
                    groupChecks = snapshot.groupChecks + looked
                )
                store.saveSnapshot(target.libraryKey, updated)
                updated
            }
        } ?: return game.group
        val diskGroups = snapshot.diskGroups(rules)
        val found = names.firstNotNullOfOrNull { diskGroups[it.lowercase()] }
        if (found != null) remakeCards(target, snapshot)
        return found ?: game.group
    }

    /**
     * Opens the folder's disk [fileName] once: its size (a disk listed without
     * one, from a download or an older folder), and the group it's for: by
     * that size, else by what's on it ([snapshotRules], the folder's). Null when it can't be opened.
     */
    private fun lookAt(fileName: String, snapshotRules: GameRules): LibraryStore.GroupCheck? {
        val uri = fileUri(fileName) ?: return null
        val fd = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull() ?: return null
        // The stream owns the descriptor: closing it closes the descriptor.
        return android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).use { stream ->
            val size = fd.statSize
            val group = snapshotRules.groupBySize(fileName, size) ?: snapshotRules.groupByContents(fileName, stream.channel)
            LibraryStore.GroupCheck(size, group?.id)
        }
    }

    /**
     * Why the folder's disk [fileName] won't start ([GameRules.startProblem]:
     * a `.2mg` whose header is written backwards); its game page says so
     * under BOOT. Null when nothing's wrong. Slow: call off the main thread.
     */
    fun startProblem(fileName: String): String? {
        val uri = fileUri(fileName) ?: return null
        return folderRules.startProblem(fileName) {
            context.contentResolver.openInputStream(uri) ?: throw java.io.IOException("Can't open $fileName")
        }
    }

    /**
     * Shows [target]'s cards, [built] from its [snapshot] with [folderEdits],
     * in one step: everything on screen is [target]'s at once. Not if
     * another folder was asked for since. The "changed" banner is the
     * folder's own: it starts off until the cheap check says otherwise.
     */
    private fun showBuilt(
        target: DiskPlace,
        snapshot: LibraryStore.Snapshot,
        built: List<LibraryGame>,
        folderEdits: LibraryEdits,
        newStatus: Status
    ) {
        if (folder != target) return
        if (shownFolder != target) {
            folderChanged = false
            fileCountHint = null
        }
        edits = folderEdits
        files = snapshot.files.associate { (name, id) ->
            name to FileRef(name, Uri.parse(target.disks.uri(id)))
        }
        subfolders = snapshot.folders.map { SubFolder(it.first, it.second) }.sortedBy { it.name.lowercase() }
        folderRules = snapshot.rules(rules)
        games = built
        status = newStatus
        shownFolder = target
    }

    /** Shows [target] with no cards ([newStatus]: not built, or no folder at all), in one step, as [showBuilt]. */
    private fun showUnbuilt(target: DiskPlace?, newStatus: Status, folderEdits: LibraryEdits, folders: List<SubFolder>, fileCount: Int?) {
        edits = folderEdits
        games = emptyList(); files = emptyMap(); folderRules = rules
        subfolders = folders
        folderChanged = false
        fileCountHint = fileCount
        status = newStatus
        shownFolder = target
    }

    /**
     * Disks in other built folders (DISK_BROWSER_DESIGN.md section 4, "A disk
     * in another folder"), from their saved file lists. No folder is read.
     */
    private suspend fun loadElsewhere(current: DiskPlace) {
        val found = withContext(Dispatchers.IO) {
            val out = HashMap<String, Elsewhere>()
            // A folder listed before its tree was kept can't give a disk's URI.
            for (snapshot in store.otherSnapshots(current.libraryKey).filter { it.treeUri.isNotEmpty() }) {
                runCatching {
                    val disks = if (snapshot.treeUri == current.disks.treeUri) current.disks
                        else DocumentDiskFolder(context, Uri.parse(snapshot.treeUri))
                    val name = (snapshot.path.lastOrNull() ?: treeFolderName(disks))
                        ?.let { "folder \"$it\"" } ?: "your main library folder"
                    for ((n, id) in snapshot.files) {
                        out.putIfAbsent(
                            n.lowercase(),
                            Elsewhere(name, Uri.parse(disks.uri(id)), snapshot.path + n)
                        )
                    }
                }
            }
            out
        }
        if (folder == current) elsewhere = found
    }

    /**
     * The picked folder's own name, read from its root id without asking the
     * provider. Phone storage ids look like "primary:Apple2/Games" (-> "Games");
     * some providers use opaque ids like "msf:1234", which give null.
     */
    private fun treeFolderName(disks: DiskFolder): String? {
        val id = disks.rootId
        val rest = id.substringAfter(':', id)
        if (rest.isEmpty() || rest.all { it.isDigit() }) return null
        return rest.split('/').lastOrNull { it.isNotEmpty() }
    }
}
