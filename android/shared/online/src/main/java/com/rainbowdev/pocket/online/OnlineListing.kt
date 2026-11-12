package com.rainbowdev.pocket.online

import androidx.compose.runtime.getValue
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

    private var job: Job? = null

    /** Lists [place] into [entries]; a listing still coming for another place is dropped. */
    fun open(place: P) {
        job?.cancel()
        loading = true
        errorMsg = null
        job = scope.launch {
            try {
                entries = withContext(io) { source.list(place) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMsg = e.message ?: "Network error"
            }
            loading = false
        }
    }

    /** The browser closed: a listing still coming is dropped. */
    fun stop() {
        job?.cancel()
    }
}
