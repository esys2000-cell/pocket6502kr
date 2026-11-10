package com.rainbowdev.pocket.library

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.media.AppDiskFolderStore
import com.rainbowdev.pocket.media.DiskChoice
import com.rainbowdev.pocket.media.DiskFormats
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
    /** The family's: which machine a game starts on, and its ROM choices. */
    rules: GameRules,
    /** The family's: where BOOT puts each game's disk. */
    slots: List<MediaSlot>,
    /** The family's: its disks' programs. */
    programs: ProgramReaders,
    /** The family's: how the library's cards are kept. */
    snapshots: SnapshotCodec
) : AndroidViewModel(application) {

    private val context get() = getApplication<Application>()

    /** The disk folder the user picked (SET FOLDER), or null. */
    var folderUri by mutableStateOf(folderStore.diskFolderUri); private set

    /** The folder being shown, and the plain list's contents of it. */
    var currentFolder by mutableStateOf<DocumentFile?>(null); private set
    var files by mutableStateOf<List<FolderEntry>>(emptyList()); private set
    var subfolders by mutableStateOf<List<FolderEntry>>(emptyList()); private set

    /** Folders above [currentFolder], for back. */
    private var stack by mutableStateOf<List<DocumentFile>>(emptyList())

    /**
     * Names of the subfolders from the disk folder down to [currentFolder], so
     * a loaded disk remembers where it lives (for EXPORT DISKS).
     */
    var path by mutableStateOf<List<String>>(emptyList()); private set

    val canGoBack: Boolean get() = stack.isNotEmpty()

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
    val library = GameLibrary(application, viewModelScope, rules, slots, programs, store)

    /** The plain list's selected rows (a long press starts selecting), by document id. */
    var selected by mutableStateOf<Set<String>>(emptySet()); private set

    /** A RENAME or DELETE is under way. */
    var editing by mutableStateOf(false); private set

    /** What the last RENAME or DELETE couldn't do, until [problemSeen]. */
    var problem by mutableStateOf<String?>(null); private set

    // Listing a folder is a slow cross-process query, so it runs on IO. Only
    // the newest request's result is shown if the user navigates quickly.
    private var generation = 0
    private var listJob: Job? = null

    init {
        openRoot(folderUri)
    }

    /** SET FOLDER picked [uri]: kept readable and writable after a restart, it becomes the disk folder, shown from the top. */
    fun folderPicked(uri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
        folderUri = uri
        folderStore.diskFolderUri = uri
        openRoot(uri)
    }

    /** Opens the browser, for [drive] if given. Re-reads the folder. */
    fun open(drive: SlotId? = null) {
        drive?.let { targetDrive = it }
        choosing = null
        show(currentFolder)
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
        val tree = folderUri ?: return
        val sub = DocumentFile.fromTreeUri(context, DocumentsContract.buildDocumentUriUsingTree(tree, documentId))
            ?: return
        currentFolder?.let { stack = stack + it }
        path = path + name
        show(sub)
    }

    fun goBack() {
        val parent = stack.lastOrNull() ?: return
        stack = stack.dropLast(1)
        path = path.dropLast(1)
        show(parent)
    }

    /**
     * The app came back to the front with the browser open: the plain list is
     * re-read; the cards only make their cheap "did the folder change?"
     * check (DISK_BROWSER_DESIGN.md section 9).
     */
    fun appResumed() {
        if (!visible) return
        show(currentFolder, reopenCards = false)
        library.folder?.let(library::open)
    }

    /**
     * The online library ([OnlineLibrary]) saved a file here: the list re-reads; the cards add
     * the new disks without an UPDATE (section 9).
     */
    fun downloadsAdded() {
        show(currentFolder, reopenCards = false)
        val tree = folderUri ?: return
        val folderId = currentFolder?.let(FolderLister::documentId) ?: return
        viewModelScope.launch {
            val entries = withContext(Dispatchers.IO) { FolderLister.list(context, tree, folderId) }.orEmpty()
            val known = library.files.keys
            library.addDownloaded(
                entries.filter { !it.isDirectory && it.name !in known }.map { it.name to it.documentId }
            )
        }
    }

    /** Where [fileName] in the current folder sits in the disk folder ("Games/x.dsk"). */
    fun pathOf(fileName: String): String? =
        (path + fileName).takeIf { parts -> parts.none(String::isEmpty) }?.joinToString("/")

    private fun openRoot(uri: Uri?) {
        stack = emptyList()
        path = emptyList()
        show(uri?.let { DocumentFile.fromTreeUri(context, it) })
    }

    fun toggleSelected(entry: FolderEntry) {
        selected = if (entry.documentId in selected) selected - entry.documentId else selected + entry.documentId
    }

    fun clearSelection() {
        selected = emptySet()
    }

    fun problemSeen() {
        problem = null
    }

    /** RENAME on the folder [folder] of the list: to [name], unless it holds a disk of [inUse]. */
    fun rename(folder: FolderEntry, name: String, inUse: List<DiskInUse>) =
        edit { editor, place -> editor.rename(folder.asChild, name, place, inUse) }

    /** DELETE on the list's [entries], unless one is or holds a disk of [inUse]. */
    fun delete(entries: List<FolderEntry>, inUse: List<DiskInUse>) =
        edit { editor, place -> editor.delete(entries.map { it.asChild }, place, inUse) }

    /** Runs [change] on the folder being shown, then shows it again, its cards too. */
    private fun edit(change: suspend (DiskFolderEditor, DiskFolderEditor.Place) -> String?) {
        val tree = folderUri ?: return
        val folder = currentFolder ?: return
        val place = DiskFolderEditor.Place(FolderLister.documentId(folder) ?: return, path)
        if (editing) return
        editing = true
        viewModelScope.launch {
            val editor = DiskFolderEditor(SafFolderDocuments(context, tree), store, tree.toString(), library::cardIds)
            problem = withContext(Dispatchers.IO) {
                try {
                    change(editor, place)
                } catch (e: java.io.IOException) {
                    "Done, but the library couldn't keep its cards here: tap BUILD in the grid."
                }
            }
            editing = false
            // Refused ("eject it first"): the rows stay selected for another go.
            if (problem == null) selected = emptySet()
            if (currentFolder == folder) show(folder)
        }
    }

    /** Shows [folder] in the plain list (one query, FolderLister) and, if [reopenCards], the grid. */
    private fun show(folder: DocumentFile?, reopenCards: Boolean = true) {
        if (folder?.uri != currentFolder?.uri) selected = emptySet()
        currentFolder = folder
        val request = ++generation
        val tree = folderUri
        val folderId = folder?.let(FolderLister::documentId)
        if (reopenCards) {
            library.open(if (tree != null && folderId != null) GameLibrary.Folder(tree, folderId, path) else null)
        }
        if (tree == null || folderId == null) {
            listJob?.cancel()
            files = emptyList()
            subfolders = emptyList()
            return
        }
        listJob = viewModelScope.launch {
            val extensions = DiskFormats.DISKS
            val (dirs, disks) = withContext(Dispatchers.IO) {
                val entries = FolderLister.list(context, tree, folderId).orEmpty()
                entries.filter { it.isDirectory }.sortedBy { it.name.lowercase() } to
                    entries.filter { !it.isDirectory && it.extension in extensions }.sortedBy { it.name.lowercase() }
            }
            if (request != generation) return@launch
            subfolders = dirs
            files = disks
        }
    }

    companion object {
        fun factory(
            application: Application,
            folderStore: AppDiskFolderStore,
            rules: GameRules,
            slots: List<MediaSlot>,
            programs: ProgramReaders,
            snapshots: SnapshotCodec
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(DiskBrowserViewModel::class.java))
                    return DiskBrowserViewModel(application, folderStore, rules, slots, programs, snapshots) as T
                }
            }
    }
}
