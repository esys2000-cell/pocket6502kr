package com.rainbowdev.pocket.saves

import kotlinx.coroutines.flow.StateFlow

/** The save states ▶ LOAD lists, kept current ([GameBookmarkManager]; in memory in tests). */
interface SaveShelf {
    /** The user's save states, newest first; null until [refreshSaves] first reads them. */
    val saves: StateFlow<List<GameBookmark>?>

    /** The last session (AUTOSAVE SESSION), if one is kept. */
    val session: StateFlow<GameBookmark?>

    /** Reads the list from storage into [saves] and [session]. Call off the main thread. */
    fun refreshSaves()

    /** Deletes the save states [ids] and their files. Call off the main thread. */
    fun deleteMany(ids: Set<String>)
}
