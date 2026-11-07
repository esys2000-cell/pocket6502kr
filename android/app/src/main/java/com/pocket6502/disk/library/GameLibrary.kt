package com.pocket6502.disk.library

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pocket6502.core.AppleModel
import com.pocket6502.core.IigsDisk
import com.pocket6502.core.KegsDiskUnpack
import com.pocket6502.disk.DiskFormats
import com.pocket6502.disk.TwoImgHeader
import com.pocket6502.roms.IigsRom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The game grid's data for the folder being browsed (DISK_BROWSER_DESIGN.md
 * section 9): cards are built only when the user taps BUILD; later opens
 * show the saved cards at once and make one cheap check of whether the
 * folder changed, offering UPDATE. Compose state; touch it on the main thread.
 */
class GameLibrary(private val context: Context, private val scope: CoroutineScope) {

    enum class Status { NO_FOLDER, NOT_BUILT, BUILDING, READY }

    /** The folder being browsed: tree, its document id, and a stable key for storage. */
    data class Folder(val treeUri: Uri, val documentId: String, val path: List<String>) {
        val key: String get() = treeUri.toString() + "|" + documentId
        val name: String get() = path.lastOrNull() ?: "Disk folder"
    }

    /** A disk file of the folder, as listed. */
    data class FileRef(val name: String, val uri: Uri)

    /** A subfolder of the folder. */
    data class SubFolder(val name: String, val documentId: String)

    var status by mutableStateOf(Status.NO_FOLDER); private set
    var folder by mutableStateOf<Folder?>(null); private set
    /** The folder [games] and [status] are for; lags [folder] while a folder loads. */
    var shownFolder by mutableStateOf<Folder?>(null); private set

    /**
     * Mid-game, the browser starts on the running game's page (section 4a):
     * once per opening of the browser, for the folder it opened on. Kept here,
     * not in the grid, so switching LIST → GRID doesn't open the page again.
     */
    var runningGamePageFor: Folder? = null; private set

    /** Call when the disk browser opens. */
    fun browserOpened() {
        runningGamePageFor = folder
    }

    /** True once, for the folder the browser opened on; then false until it opens again. */
    fun takeRunningGamePage(forFolder: Folder?): Boolean {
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

    private val store = LibraryStore(context)
    private var catalog: DiskCatalog? = null
    private var edits = LibraryEdits()
    private var job: Job? = null

    /**
     * Every read-change-save of the saved file list and edits waits its turn,
     * so two at once (several downloads ending together, a zip's disks) can't
     * read the same old list and save over each other.
     */
    private val saveLock = Mutex()

    init {
        // Under the lock: never deletes the temp file of a save in progress.
        scope.launch(Dispatchers.IO) { saveLock.withLock { store.deleteLeftoverTemps() } }
    }

    private suspend fun catalog(): DiskCatalog =
        catalog ?: withContext(Dispatchers.IO) { DiskCatalog.load(context) }.also { catalog = it }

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
        folder?.let { GamePictures.file(context, it.key, game.id) }

    fun clearPicture(game: LibraryGame) {
        val file = pictureFile(game) ?: return
        scope.launch {
            withContext(Dispatchers.IO) { file.delete() }
            touchPicture(game.id)
        }
    }

    /**
     * SET AS PICTURE: finds the card of the disk at [diskPath]; [save] writes
     * the picture to the given file. Returns the message to show.
     */
    suspend fun setPicture(treeUri: Uri, diskPath: String, save: suspend (java.io.File) -> Boolean): String {
        // Mid-game the browser is closed: load the catalog just for this, without keeping it.
        val cat = catalog ?: withContext(Dispatchers.IO) { DiskCatalog.load(context) }
        val lookup = withContext(Dispatchers.IO) { GamePictures.find(context, treeUri, diskPath, cat) }
        return when (lookup) {
            is GamePictures.Lookup.Problem -> lookup.message
            is GamePictures.Lookup.Found -> {
                val target = lookup.target
                // A home-made card gets its saved id first, so the picture
                // stays with it when files are added or renamed.
                var id = target.game.id
                if (GameGrouper.needsPin(id)) {
                    val current = folder?.takeIf { it.key == target.folderKey }
                    val before = if (current != null) edits else withContext(Dispatchers.IO) { store.edits(target.folderKey) }
                    val (after, newId) = pinned(before, target.game, target.folderKey)
                    id = newId
                    withContext(Dispatchers.IO) { saveLock.withLock { store.saveEdits(target.folderKey, after) } }
                    if (current != null && folder == current) {
                        edits = after
                        withContext(Dispatchers.IO) { store.snapshot(current.key) }?.let { applySnapshot(current, it) }
                    }
                }
                val file = GamePictures.file(context, target.folderKey, id)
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
    fun open(newFolder: Folder?) {
        job?.cancel()
        folder = newFolder
        folderChanged = false
        fileCountHint = null
        if (newFolder == null) {
            status = Status.NO_FOLDER
            games = emptyList(); subfolders = emptyList(); files = emptyMap()
            shownFolder = null
            return
        }
        job = scope.launch {
            val snapshot = withContext(Dispatchers.IO) { store.snapshot(newFolder.key) }
            edits = withContext(Dispatchers.IO) { store.edits(newFolder.key) }
            if (snapshot == null) {
                games = emptyList(); files = emptyMap()
                status = Status.NOT_BUILT
                shownFolder = newFolder
                // Subfolders are still shown, so the user can go into one.
                val entries = withContext(Dispatchers.IO) {
                    FolderLister.list(context, newFolder.treeUri, newFolder.documentId)
                }.orEmpty()
                if (folder != newFolder) return@launch
                subfolders = entries.filter { it.isDirectory }.map { SubFolder(it.name, it.documentId) }
                    .sortedBy { it.name.lowercase() }
                fileCountHint = entries.count { !it.isDirectory && isDisk(it.name) }
                return@launch
            }
            applySnapshot(newFolder, snapshot)
            status = Status.READY
            shownFolder = newFolder
            loadElsewhere(newFolder)
            val modified = withContext(Dispatchers.IO) {
                FolderLister.lastModified(context, newFolder.treeUri, newFolder.documentId)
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
     * one listing of the folder (BUILD's), and rebuilds the cards: 3.5" IIgs
     * disks get their badge without an UPDATE. Only where the IIgs is
     * offered, the one use of the sizes ([iigsDisks]).
     */
    private suspend fun fillMissingSizes(target: Folder) {
        if (!AppleModel.IIGS.offered) return
        val listed = withContext(Dispatchers.IO) {
            FolderLister.list(context, target.treeUri, target.documentId)
        }?.filter { !it.isDirectory }?.associate { it.name to it.size } ?: return
        val updated = withContext(Dispatchers.IO) {
            saveLock.withLock {
                store.snapshot(target.key)?.withListedSizes(listed)?.also { store.saveSnapshot(target.key, it) }
            }
        } ?: return
        if (folder == target) applySnapshot(target, updated)
    }

    /** BUILD, UPDATE and REFRESH: list the folder and make its cards. */
    fun build() {
        val target = folder ?: return
        job?.cancel()
        job = scope.launch {
            status = Status.BUILDING
            folderChanged = false
            progress = 0 to (fileCountHint ?: 0)
            val entries = withContext(Dispatchers.IO) {
                FolderLister.list(context, target.treeUri, target.documentId)
            }
            if (entries == null) {
                status = if (games.isEmpty()) Status.NOT_BUILT else Status.READY
                return@launch
            }
            val modified = withContext(Dispatchers.IO) {
                FolderLister.lastModified(context, target.treeUri, target.documentId)
            }
            val disks = entries.filter { !it.isDirectory && isDisk(it.name) }
            val sizes = disks.associate { it.name to it.size }
            val before = withContext(Dispatchers.IO) { store.snapshot(target.key) }
            val snapshot = LibraryStore.Snapshot(
                files = disks.map { it.name to it.documentId },
                folders = entries.filter { it.isDirectory }.map { it.name to it.documentId },
                folderModified = modified,
                builtAt = System.currentTimeMillis(),
                treeUri = target.treeUri.toString(),
                path = target.path,
                sizes = sizes,
                iigsChecks = before?.checksStillValid(sizes).orEmpty()
            )
            progress = 0 to disks.size
            val cat = catalog()
            val iigs = iigsDisks(snapshot)
            // Cards appear as they're ready: group in slices, growing the shown list.
            val names = disks.map { it.name }
            val slice = 400
            var done = 0
            while (done < names.size && folder == target) {
                done = minOf(names.size, done + slice)
                val partial = withContext(Dispatchers.Default) { GameGrouper.build(names.take(done), cat, edits, iigs) }
                applyFiles(target, snapshot, partial)
                progress = done to names.size
            }
            if (folder != target) return@launch
            withContext(Dispatchers.IO) { saveLock.withLock { store.saveSnapshot(target.key, snapshot) } }
            status = Status.READY
            shownFolder = target
            loadElsewhere(target)
        }
    }

    /**
     * The Asimov Library just saved [added] (name, document id) into this
     * folder: add them without an UPDATE, all in one save (a zip's disks
     * arrive together).
     */
    fun addDownloaded(added: List<Pair<String, String>>) {
        val target = folder ?: return
        val disks = added.filter { (name, _) -> isDisk(name) }
        if (status != Status.READY || disks.isEmpty()) return
        scope.launch {
            val updated = saveLock.withLock {
                val snapshot = withContext(Dispatchers.IO) { store.snapshot(target.key) } ?: return@launch
                val have = snapshot.files.mapTo(HashSet()) { it.first }
                val new = disks.filter { (name, _) -> name !in have }.distinctBy { it.first }
                if (new.isEmpty()) return@launch
                val updated = snapshot.copy(
                    files = snapshot.files + new,
                    folderModified = withContext(Dispatchers.IO) {
                        FolderLister.lastModified(context, target.treeUri, target.documentId)
                    }
                )
                withContext(Dispatchers.IO) { store.saveSnapshot(target.key, updated) }
                updated
            }
            if (folder == target) applySnapshot(target, updated)
        }
    }

    fun rename(game: LibraryGame, title: String?) {
        val key = folder?.key ?: return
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
        val key = folder?.key ?: return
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
        val key = folder?.key ?: return
        val pick = game.bootPick(fileName)
        edit { e0 ->
            val (e, id) = pinned(e0, game, key)
            if (pick == null) e.copy(boots = e.boots - id)
            else e.copy(boots = e.boots + (id to pick.lowercase()))
        }
    }

    /** ROM on a IIgs game's page: the ROM BOOT starts [game] on from now on; null: AUTO (no edit). */
    fun setIigsRom(game: LibraryGame, rom: IigsRom?) {
        val key = folder?.key ?: return
        if (!game.isIIgs) return
        edit { e0 ->
            val (e, id) = pinned(e0, game, key)
            e.copy(roms = if (rom == null) e.roms - id else e.roms + (id to rom))
        }
    }

    /** The catalog's programs for [game]'s disk: saving the same list keeps no edit. */
    fun catalogPrograms(game: LibraryGame): List<String> =
        catalog?.games?.get(game.id)?.contains.orEmpty()

    /** The folder's file [fileName], for reading the disk (PROGRAMS ON DISK). */
    fun fileUri(fileName: String): Uri? = files[fileName]?.uri

    /**
     * The directory of the folder's disk [fileName] (PROGRAMS ON DISK, START A
     * TITLE…), or null when it can't be read. Slow: call off the main thread.
     * 5.25" disks only: at most 1 MB is read, so a hard disk never is.
     */
    fun readDirectory(fileName: String): List<DiskDirectory.Entry>? {
        if (!DiskDirectory.canRead(fileName)) return null
        val uri = fileUri(fileName) ?: return null
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(64 * 1024)
                val limit = DiskDirectory.MAX_FILE_BYTES + 1
                while (out.size() < limit) {
                    val n = input.read(buf, 0, minOf(buf.size, limit - out.size()))
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
                val bytes = out.toByteArray()
                if (bytes.size > DiskDirectory.MAX_FILE_BYTES) null else DiskDirectory.entries(fileName, bytes)
            }
        }.getOrNull()
    }

    /**
     * MOVE TO TITLE… of [fileName] from the card [from] to [to]; null makes a
     * new card of the disk alone. Home-made cards on both ends get a saved
     * id first, so the move doesn't change which card is which.
     */
    fun move(fileName: String, from: LibraryGame, to: LibraryGame?, asCatalogDisk: String? = null) {
        val folderKey = folder?.key ?: return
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
            val old = GamePictures.file(context, folderKey, game.id)
            if (old.exists()) old.renameTo(GamePictures.file(context, folderKey, id))
            touchPicture(id)
        }
        return out to id
    }

    /** True if MOVE TO TITLE… was used on [fileName] in this folder. */
    fun isMoved(fileName: String): Boolean = edits.isMoved(fileName)

    /** PUT BACK: undoes MOVE TO TITLE… for [fileName]. */
    fun putBack(fileName: String) = edit { it.withoutMove(fileName) }

    private fun edit(change: (LibraryEdits) -> LibraryEdits) {
        val target = folder ?: return
        edits = change(edits)
        val saved = edits
        scope.launch {
            withContext(Dispatchers.IO) { saveLock.withLock { store.saveEdits(target.key, saved) } }
            val snapshot = withContext(Dispatchers.IO) { store.snapshot(target.key) } ?: return@launch
            if (folder == target) applySnapshot(target, snapshot)
        }
    }

    private suspend fun applySnapshot(target: Folder, snapshot: LibraryStore.Snapshot) {
        val cat = catalog()
        val built = withContext(Dispatchers.Default) {
            GameGrouper.build(snapshot.files.map { it.first }, cat, edits, iigsDisks(snapshot))
        }
        applyFiles(target, snapshot, built)
    }

    /**
     * The folder's IIgs disks the catalog doesn't know ([IigsDisk]). None
     * where the IIgs isn't offered: those builds treat every disk as before.
     */
    private fun iigsDisks(snapshot: LibraryStore.Snapshot): Set<String> =
        if (AppleModel.IIGS.offered) snapshot.iigsDisks() else emptySet()

    /**
     * Is [game] a IIgs game? For a card the catalog doesn't know, first runs
     * [IigsDisk.hasIigsFiles] on each of its disks not checked yet (only
     * directory blocks are read), remembers the answers in the folder's
     * snapshot, and rebuilds the cards when one turned out to be a IIgs disk.
     * Called when the card's page opens and before BOOT. The answer is the
     * snapshot's, so it's the same when the other call did the checking,
     * and the cards are rebuilt then too if they don't show it yet.
     */
    suspend fun iigsGame(game: LibraryGame): Boolean {
        if (game.inCatalog || game.isIIgs || !AppleModel.IIGS.offered) return game.isIIgs
        val target = folder ?: return false
        val names = game.presentDisks.map { it.fileName }
        val snapshot = withContext(Dispatchers.IO) {
            saveLock.withLock {
                val snapshot = store.snapshot(target.key) ?: return@withLock null
                val looked = names.filter(snapshot::needsIigsCheck)
                    .mapNotNull { name -> lookAt(name)?.let { name to it } }.toMap()
                if (looked.isEmpty()) return@withLock snapshot
                val updated = snapshot.copy(
                    // statSize is -1 when the storage doesn't say: no size kept then.
                    sizes = snapshot.sizes + looked.mapValues { it.value.size }.filterValues { it > 0 },
                    iigsChecks = snapshot.iigsChecks + looked
                )
                store.saveSnapshot(target.key, updated)
                updated
            }
        } ?: return false
        val iigsDisks = iigsDisks(snapshot)
        val isIIgs = names.any { it.lowercase() in iigsDisks }
        if (isIIgs && folder == target) applySnapshot(target, snapshot)
        return isIIgs
    }

    /**
     * Opens the folder's disk [fileName] once: its size (a disk listed without
     * one, from a download or an older folder), and whether it's a IIgs disk:
     * 3.5" by that size, else by its files ([IigsDisk]). Null when it can't be opened.
     */
    private fun lookAt(fileName: String): LibraryStore.IigsCheck? {
        val uri = fileUri(fileName) ?: return null
        val fd = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull() ?: return null
        // The stream owns the descriptor: closing it closes the descriptor.
        return android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).use { stream ->
            val size = fd.statSize
            val iigs = IigsDisk.isThreeAndAHalf(fileName, size) || IigsDisk.hasIigsFiles(fileName, stream.channel)
            LibraryStore.IigsCheck(size, iigs)
        }
    }

    /**
     * The folder's disk [fileName] is a `.2mg` whose header is written
     * backwards ([TwoImgHeader.isBackwards]), so no emulator starts it; its
     * game page says so under BOOT. Reads only the first bytes, of the disk
     * inside a `.zip` / `.gz` too. Slow: call off the main thread.
     */
    fun headerBackwards(fileName: String): Boolean {
        val uri = fileUri(fileName) ?: return false
        return runCatching {
            val (name, start) = KegsDiskUnpack.start(fileName, TwoImgHeader.MAGIC_SIZE) {
                context.contentResolver.openInputStream(uri) ?: throw java.io.IOException("Can't open $fileName")
            }
            TwoImgHeader.isBackwards(name, start)
        }.getOrDefault(false)
    }

    private fun applyFiles(target: Folder, snapshot: LibraryStore.Snapshot, built: List<LibraryGame>) {
        if (folder != target) return
        files = snapshot.files.associate { (name, id) ->
            name to FileRef(name, android.provider.DocumentsContract.buildDocumentUriUsingTree(target.treeUri, id))
        }
        subfolders = snapshot.folders.map { SubFolder(it.first, it.second) }.sortedBy { it.name.lowercase() }
        games = built
    }

    /**
     * Disks in other built folders (DISK_BROWSER_DESIGN.md section 4, "A disk
     * in another folder"), from their saved file lists. No folder is read.
     */
    private suspend fun loadElsewhere(current: Folder) {
        val found = withContext(Dispatchers.IO) {
            val out = HashMap<String, Elsewhere>()
            for (file in store.allSnapshotFiles()) {
                runCatching {
                    val json = JSONObject(file.readText())
                    val meta = json.optJSONObject("meta") ?: return@runCatching
                    if (meta.optString("key") == current.key) return@runCatching
                    val tree = Uri.parse(meta.getString("tree"))
                    val path = meta.optString("path").split('/').filter { it.isNotEmpty() }
                    val name = (path.lastOrNull() ?: treeFolderName(tree))
                        ?.let { "folder \"$it\"" } ?: "your main disk folder"
                    val array = json.getJSONArray("files")
                    for (i in 0 until array.length()) {
                        val o = array.getJSONObject(i)
                        val n = o.getString("n")
                        out.putIfAbsent(
                            n.lowercase(),
                            Elsewhere(
                                name,
                                android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, o.getString("id")),
                                path + n
                            )
                        )
                    }
                }
            }
            out
        }
        if (folder == current) elsewhere = found
    }

    /**
     * The picked folder's own name, read from its tree id without asking the
     * provider. Phone storage ids look like "primary:Apple2/Games" (-> "Games");
     * some providers use opaque ids like "msf:1234", which give null.
     */
    private fun treeFolderName(tree: Uri): String? {
        val id = runCatching { android.provider.DocumentsContract.getTreeDocumentId(tree) }.getOrNull()
            ?: return null
        val rest = id.substringAfter(':', id)
        if (rest.isEmpty() || rest.all { it.isDigit() }) return null
        return rest.split('/').lastOrNull { it.isNotEmpty() }
    }

    private fun isDisk(name: String): Boolean =
        DiskFormats.isDisk(name)
}
