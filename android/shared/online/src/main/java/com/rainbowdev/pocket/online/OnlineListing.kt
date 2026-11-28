package com.rainbowdev.pocket.online

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The browser's list: what [source] has in the place opened last, read in [scope]. */
class OnlineListing<P : Any>(
    private val source: OnlineSource<P>,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    var entries by mutableStateOf<List<OnlineEntry<P>>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var errorMsg by mutableStateOf<String?>(null)
        private set

    /** The place [entries] (or [errorMsg]) is for, once it's read; null while nothing is. */
    var listed by mutableStateOf<P?>(null)
        private set

    /**
     * How many times a place has been [open]ed: something waiting for a
     * place to list notes this first, so entries read before it asked (kept
     * from the last time the browser was open) don't count.
     */
    var opens by mutableIntStateOf(0)
        private set

    private var job: Job? = null

    /** Lists [place] into [entries]; a listing still coming for another place is dropped. */
    fun open(place: P) {
        job?.cancel()
        opens++
        loading = true
        errorMsg = null
        listed = null
        job = scope.launch {
            try {
                entries = withContext(io) { source.list(place) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMsg = e.message ?: "Network error"
            }
            listed = place
            loading = false
        }
    }

    /** The browser closed: a listing still coming is dropped. */
    fun stop() {
        job?.cancel()
    }
}
