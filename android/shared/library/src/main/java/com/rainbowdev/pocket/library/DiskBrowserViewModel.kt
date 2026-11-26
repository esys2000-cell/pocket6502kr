package com.rainbowdev.pocket.library

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.RomChoices
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.anyMayTake
import com.rainbowdev.pocket.media.AppDiskFolderStore
import com.rainbowdev.pocket.media.DiskChoice
import com.rainbowdev.pocket.media.DiskDocument
import com.rainbowdev.pocket.media.DiskFolder
import com.rainbowdev.pocket.media.DiskPlace
import com.rainbowdev.pocket.media.DocumentDiskFolder
import com.rainbowdev.pocket.media.DriveContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The disk browser: which folder is open, the plain list's files, the way
 * back, the drive a disk goes into, and the grid's cards ([library]).
 *
 * Lives in a ViewModel, not the screen, so none of it is lost when Android
 * rebuilds the screen (a keyboard attached, split screen, a fold): the open
 * folder stays open and a BUILD in progress carries on.
 */
class DiskBrowserViewModel(
    application: Application,
    private val folderStore: AppDiskFolderStore,
    /** The families': which machine a game starts on. */
    rules: GameRules,
    /** The families': which machine each file is for. */
    machines: FileMachines,
    /** The app's ROMs: which ones a game can be started on. */
    roms: RomChoices,
    /** The app's models: which ones a game can be started on. */
    models: ModelCatalog,
    /** The family's: where BOOT puts each game's disk; the files the list shows are those they take. */
    private val slots: List<MediaSlot>,
    /** Every machine's disk readers, a game asking its own ([MachineReaders.of]). */
    programs: MachineReaders,
    /** The family's: how the library's cards are kept. */
    snapshots: SnapshotCodec
) : AndroidViewModel(application) {

    private val context get() = getApplication<Application>()

    /** The disk folder the user picked (SET FOLDER), or null. */
    var disks by mutableStateOf(folderStore.diskFolderUri?.let(::disksAt)); private set

    /**
     * The folder asked for, with its path from [disks] so a loaded disk
     * remembers where it lives (for EXPORT FILES). Its [listing] shows once
     * it's read.
     */
    var place by mutableStateOf<DiskPlace?>(null); private set

    /** The plain list on screen: one folder's, whole; it lags [place] while that one is read. */
    var listing by mutableStateOf<Listing?>(null); private set

    /** Folders above [place], for back. */
    private var stack by mutableStateOf<List<DiskPlace>>(emptyList())

    /** The browser is showing. */
    var visible by mutableStateOf(false); private set

    /** What a tapped disk is for: a [DiskChoice], or null for a drive ([targetDrive]). */
    var choosing by mutableStateOf<DiskChoice?>(null); private set

    /** [openToChoose] opened the browser itself, so [finishChoosing] closes it. */
    private var closeAfterChoosing = false

    /** The drive the user picked for disks; null for the machine's first ([DriveContents.target]). */
    var targetDrive by mutableStateOf<SlotId?>(null)

    private val store = LibraryStore(application, snapshots, programs)

    /** The grid's cards for the folder being shown. */
    val library = GameLibrary(application, viewModelScope, rules, machines, roms, models, slots, programs, store)

    /** The plain list's RENAME and DELETE. */
    private val editor = DiskFolderEditor(store, library::cardIds)

    /** The plain list's selected rows (a long press starts selecting), by document id. */
    var selected by mutableStateOf<Set<String>>(emptySet()); private set

    /** The game grid's selected cards and folder tiles (a long press starts selecting). */
    var cardSelection by mutableStateOf(CardSelection()); private set

    /** A RENAME or DELETE is under way. */
    var editing by mutableStateOf(false); private set

    /** What the last RENAME or DELETE couldn't do, until [problemSeen]. */
    var problem by mutableStateOf<String?>(null); private set

    // Listing a folder is a slow cross-process query, so it runs on IO. Only
    // the newest request's result is shown if the user navigates quickly.
    private var generation = 0
    private var listJob: Job? = null

    init {
        openRoot()
    }

    /** SET FOLDER picked [uri]: kept readable and writable after a restart, it becomes the disk folder, shown from the top. */
    fun folderPicked(uri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
        disks = disksAt(uri)
        folderStore.diskFolderUri = uri
        openRoot()
    }

    /** Opens the browser, for [drive] if given. Re-reads the folder. */
    fun open(drive: SlotId? = null) {
        drive?.let { targetDrive = it }
        choosing = null
        show(place)
        library.browserOpened()
        visible = true
    }

    /**
     * Chooses a disk for [choice] instead of a drive: from the drive panel
     * (the browser is open) or from elsewhere (it opens).
     * [finishChoosing] then goes back to where that started.
     */
    fun openToChoose(choice: DiskChoice) {
        closeAfterChoosing = !visible
        if (!visible) open()
        choosing = choice
    }

    /** A disk was chosen ([openToChoose]), or not: back to the drives, or closed if it opened for this. */
    fun finishChoosing() {
        if (closeAfterChoosing) close() else choosing = null
    }

    fun close() {
        visible = false
        choosing = null
    }

    /** The browser itself went away: the cards let go of the catalog. */
    fun released() = library.release()

    fun openSubfolder(name: String, documentId: String) {
        val here = place ?: return
        stack = stack + here
        show(here.inside(name, documentId))
    }

    fun goBack() {
        val parent = stack.lastOrNull() ?: return
        stack = stack.dropLast(1)
        show(parent)
    }

    /**
     * The app came back to the front with the browser open: the plain list is
     * re-read; the cards only make their cheap "did the folder change?"
     * check (DISK_BROWSER_DESIGN.md section 9).
     */
    fun appResumed() {
        if (!visible) return
        show(place, reopenCards = false)
        library.folder?.let(library::open)
    }

    /**
     * The online library ([OnlineLibrary]) saved a download: its files share a card from
     * now on; the list re-reads; the cards add the new disks without an UPDATE (section 9).
     */
    fun downloadSaved(saved: DownloadSaved) {
        library.recordDownload(saved)
        show(place, reopenCards = false)
        val here = place ?: return
        viewModelScope.launch {
            val entries = withContext(Dispatchers.IO) { here.disks.list(here.documentId) }.orEmpty()
            val known = library.files.keys
            library.addDownloaded(
                entries.filter { !it.isDirectory && it.name !in known }.map { it.name to it.documentId }
            )
        }
    }

    private fun openRoot() {
        stack = emptyList()
        show(disks?.let(DiskPlace::root))
    }

    /** The disk folder at [uri], or null when it isn't one the document service can give. */
    private fun disksAt(uri: Uri): DiskFolder? = runCatching { DocumentDiskFolder(context, uri) }.getOrNull()

    fun toggleSelected(entry: DiskDocument) {
        selected = if (entry.documentId in selected) selected - entry.documentId else selected + entry.documentId
    }

    fun clearSelection() {
        selected = emptySet()
    }

    fun toggleCard(game: LibraryGame) {
        cardSelection = cardSelection.toggleGame(game.id)
    }

    fun toggleFolderTile(folder: GameLibrary.SubFolder) {
        cardSelection = cardSelection.toggleFolder(folder.documentId)
    }

    fun clearCardSelection() {
        cardSelection = CardSelection()
    }

    fun problemSeen() {
        problem = null
    }

    /** RENAME on the folder [folder] of the list: to [name], unless it holds a disk of [inUse]. */
    fun rename(folder: DiskDocument, name: String, inUse: List<DiskInUse>) =
        edit(listing?.place, ::clearSelection) { here -> editor.rename(folder, name, here, inUse) }

    /** DELETE on the list's [entries], unless one is or holds a disk of [inUse]. */
    fun delete(entries: List<DiskDocument>, inUse: List<DiskInUse>) =
        edit(listing?.place, ::clearSelection) { here -> editor.delete(entries, here, inUse) }

    /**
     * DELETE in the grid: [deletion]'s files and folders, in the folder whose
     * cards are on screen, unless one is or holds a disk of [inUse]. As the
     * list's DELETE, so a card's name, picture and settings go too.
     */
    fun deleteCards(deletion: CardDeletion, inUse: List<DiskInUse>) =
        edit(library.settledFolder, ::clearCardSelection) { here ->
            val entries = here.disks.list(here.documentId) ?: return@edit "Can't read this folder"
            val folderIds = deletion.folders.mapTo(HashSet()) { it.documentId }
            val files = deletion.files.toSet()
            editor.delete(entries.filter { if (it.isDirectory) it.documentId in folderIds else it.name in files }, here, inUse)
        }

    /**
     * Runs [change] on [here], the folder whose rows or cards are on screen
     * (and selected), then shows it again, its cards too; [onDone] clears
     * the selection when it went through.
     */
    private fun edit(here: DiskPlace?, onDone: () -> Unit, change: suspend (DiskPlace) -> String?) {
        if (here == null || editing) return
        editing = true
        viewModelScope.launch {
            problem = withContext(Dispatchers.IO) {
                try {
                    change(here)
                } catch (e: java.io.IOException) {
                    "Done, but the library couldn't save its cards for this folder. Tap BUILD in the grid."
                }
            }
            editing = false
            // Refused ("eject it first"): the selection stays for another go.
            if (problem == null) onDone()
            if (place == here) show(here)
        }
    }

    /** Shows [folder] in the plain list (one query) and, if [reopenCards], the grid. */
    private fun show(folder: DiskPlace?, reopenCards: Boolean = true) {
        if (folder != place) {
            selected = emptySet()
            cardSelection = CardSelection()
        }
        place = folder
        val request = ++generation
        if (reopenCards) library.open(folder)
        if (folder == null) {
            listJob?.cancel()
            listing = null
            return
        }
        // The list on screen stays, whole, until this folder is read.
        listJob = viewModelScope.launch {
            val read = withContext(Dispatchers.IO) {
                val entries = folder.disks.list(folder.documentId).orEmpty()
                // Every file, but hidden ones (.nomedia): those no machine plays show muted.
                val files = entries.filter { !it.isDirectory && !it.name.startsWith(".") }.sortedBy { it.name.lowercase() }
                Listing(
                    folder,
                    subfolders = entries.filter { it.isDirectory }.sortedBy { it.name.lowercase() },
                    files = files,
                    unplayable = files.filterNot { slots.anyMayTake(it.name) }.mapTo(HashSet()) { it.name }
                )
            }
            if (request != generation) return@launch
            listing = read
        }
    }

    companion object {
        fun factory(
            application: Application,
            folderStore: AppDiskFolderStore,
            rules: GameRules,
            machines: FileMachines,
            roms: RomChoices,
            models: ModelCatalog,
            slots: List<MediaSlot>,
            programs: MachineReaders,
            snapshots: SnapshotCodec
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(DiskBrowserViewModel::class.java))
                    return DiskBrowserViewModel(application, folderStore, rules, machines, roms, models, slots, programs, snapshots) as T
                }
            }
    }
}

/** One folder's plain list: its [subfolders] and its [files], those no machine plays among them, as read together. */
data class Listing(
    val place: DiskPlace,
    val subfolders: List<DiskDocument>,
    /** Every file of the folder, but hidden ones. */
    val files: List<DiskDocument>,
    /** The names of [files] no machine's drive takes (a zip may, until it's opened): the list shows them muted. */
    val unplayable: Set<String> = emptySet()
) {
    /** True when a machine's drive may take [fileName]. */
    fun playable(fileName: String): Boolean = fileName !in unplayable

    /** Where its [fileName] sits in the disk folder ("Games/x.dsk"), for EXPORT FILES. */
    fun pathOf(fileName: String): String? =
        (place.path + fileName).takeIf { parts -> parts.none(String::isEmpty) }?.joinToString("/")
}
