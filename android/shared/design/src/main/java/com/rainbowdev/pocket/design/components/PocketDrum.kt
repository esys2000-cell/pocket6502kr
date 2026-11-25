package com.rainbowdev.pocket.design.components

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.theme.PocketTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

/**
 * A drum of [stops] under its [title], turned like a combination lock's
 * wheel: dragged, or flicked to coast a few stops; it always comes to rest
 * with one stop in its window. [onStep] is called for each stop that passes
 * the window (the click a real drum makes), [onSettle] once it has come to
 * rest on a stop other than the one it last settled on ([DrumRest]).
 * Tapping the stop above or below the window turns the drum to it.
 *
 * [selected] is the stop it starts on. From then on the drum is the choice
 * (nothing else changes it while the drum is shown), so it never waits for
 * [selected] to catch up with what it settled on. The stops are short lists
 * (a handful of choices), so all of them can be read by scrolling.
 *
 * It's as wide as its widest stop or title, so drums side by side each take
 * only the room their names need.
 */
@Composable
fun <T> PocketDrum(
    title: String,
    stops: List<T>,
    selected: T,
    label: (T) -> String,
    onStep: () -> Unit,
    onSettle: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedIndex = stops.indexOf(selected).coerceAtLeast(0)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val stopPx = with(LocalDensity.current) { STOP_HEIGHT.toPx() }
    val centred by remember(state, stops.size, stopPx) {
        derivedStateOf { centredStop(state.turned(stopPx), stopPx, stops.size) }
    }
    val scope = rememberCoroutineScope()
    val rest = remember(state) { DrumRest(selectedIndex) }
    val nowStops by rememberUpdatedState(stops)
    val step by rememberUpdatedState(onStep)
    val settle by rememberUpdatedState(onSettle)

    // A click for each stop passing the window.
    LaunchedEffect(state) {
        snapshotFlow { centred }.distinctUntilChanged().drop(1).collect { step() }
    }
    // Come to rest: the stop in the window is the choice.
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.distinctUntilChanged().filter { !it }.collect {
            if (rest.cameToRest(centred)) nowStops.getOrNull(centred)?.let(settle)
        }
    }

    Column(modifier.width(drumWidth(title, stops.map(label)))) {
        DrumTitle(title)
        Box(Modifier.fillMaxWidth().height(STOP_HEIGHT * VISIBLE_STOPS)) {
            LazyColumn(
                state = state,
                flingBehavior = rememberSnapFlingBehavior(state),
                // Room above the first stop and below the last, so each can rest in the window.
                contentPadding = PaddingValues(vertical = STOP_HEIGHT * (VISIBLE_STOPS / 2)),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = title }
            ) {
                itemsIndexed(stops) { index, stop ->
                    val inWindow = index == centred
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(STOP_HEIGHT)
                            .graphicsLayer {
                                val fromWindow = stopsFromWindow(index, state.turned(stopPx), stopPx)
                                val face = faceOf(fromWindow)
                                alpha = face.coerceAtLeast(MIN_ALPHA)
                                scaleY = face
                                translationY = roundShift(fromWindow, stopPx)
                            }
                            .selectable(selected = inWindow, role = Role.RadioButton) {
                                scope.launch { state.animateScrollToItem(index) }
                            }
                    ) {
                        StopText(label(stop), if (inWindow) PocketTheme.colors.PhosphorBright else PocketTheme.colors.Phosphor)
                    }
                }
            }
            Window(PocketTheme.colors.Amber.copy(alpha = 0.6f))
        }
    }
}

/**
 * A drum that can't turn, beside ones that can: [title] over its one stop,
 * [value], dimmed in a dimmed window, the same size and place as a
 * [PocketDrum]'s, so a row of drums keeps its shape whichever can turn.
 */
@Composable
fun FixedDrum(title: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.width(drumWidth(title, listOf(value))).semantics(mergeDescendants = true) {}) {
        DrumTitle(title)
        Box(Modifier.fillMaxWidth().height(STOP_HEIGHT * VISIBLE_STOPS)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.align(Alignment.Center).fillMaxWidth().height(STOP_HEIGHT)) {
                StopText(value, PocketTheme.colors.PhosphorMuted)
            }
            Window(PocketTheme.colors.PhosphorMuted.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun DrumTitle(title: String) {
    Text(title, style = titleStyle(), maxLines = 1, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
private fun StopText(text: String, color: Color) {
    Text(text, style = stopStyle(), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = STOP_PADDING))
}

/** The window the resting stop shows in, its frame [color]. */
@Composable
private fun BoxScope.Window(color: Color) {
    Box(
        Modifier
            .align(Alignment.Center)
            .fillMaxWidth()
            .height(STOP_HEIGHT)
            .border(1.dp, color, RoundedCornerShape(5.dp))
    )
}

@Composable
private fun titleStyle() = TextStyle(color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 11.sp)

@Composable
private fun stopStyle() = TextStyle(fontFamily = PocketTheme.fontFamily, fontSize = 12.sp)

/** Room for the widest of [title] and [stops], each stop with its padding. */
@Composable
private fun drumWidth(title: String, stops: List<String>): Dp {
    val measurer = rememberTextMeasurer()
    val titleStyle = titleStyle()
    val stopStyle = stopStyle()
    val density = LocalDensity.current
    val px = remember(title, stops, titleStyle, stopStyle, density) {
        val widest = stops.maxOfOrNull { measurer.measure(it, stopStyle, maxLines = 1).size.width } ?: 0
        maxOf(measurer.measure(title, titleStyle, maxLines = 1).size.width, widest + with(density) { (STOP_PADDING * 2).roundToPx() })
    }
    return with(density) { px.toDp() }
}

/**
 * Which rests of a drum are new choices: one on a stop other than the last
 * it settled on (at first, [start]'s). Kept by the drum itself, not read back
 * from its caller, whose copy of the choice may not have caught up yet.
 */
internal class DrumRest(start: Int) {
    private var settled = start

    /** The drum came to rest on stop [at]: true when that's a new choice. */
    fun cameToRest(at: Int): Boolean {
        if (at == settled) return false
        settled = at
        return true
    }
}

/** How far the drum has turned from its first stop, in pixels: the stops are all [stopPx] tall. */
private fun LazyListState.turned(stopPx: Float): Float = firstVisibleItemIndex * stopPx + firstVisibleItemScrollOffset

/** The stop in the window when the drum has [turned] (pixels from the first of [count] stops, each [stopPx] tall). */
internal fun centredStop(turned: Float, stopPx: Float, count: Int): Int =
    if (count == 0 || stopPx <= 0f) 0 else (turned / stopPx).roundToInt().coerceIn(0, count - 1)

/** How many stops [index] is from the window (negative: above it) when the drum has [turned]. */
internal fun stopsFromWindow(index: Int, turned: Float, stopPx: Float): Float =
    if (stopPx <= 0f) 0f else index - turned / stopPx

/**
 * How much of a stop's face shows, 1 in the window: the drum is round, so a
 * stop [fromWindow] stops away is turned [STOP_ANGLE] radians each, and seen
 * squashed by the cosine; none past a quarter turn.
 */
internal fun faceOf(fromWindow: Float): Float = cos(abs(fromWindow) * STOP_ANGLE).toFloat().coerceAtLeast(0f)

/**
 * How far a stop [fromWindow] stops away moves towards the window, in
 * pixels, to sit where it would on a round drum: [STOP_ANGLE] round, a face
 * is [stopPx] / [STOP_ANGLE] × sin(angle) from the middle, not laid flat at
 * fromWindow × [stopPx]. Past a quarter turn it stays at the drum's edge.
 */
internal fun roundShift(fromWindow: Float, stopPx: Float): Float {
    val angle = (fromWindow * STOP_ANGLE).coerceIn(-PI / 2, PI / 2)
    return (stopPx / STOP_ANGLE * sin(angle) - fromWindow * stopPx).toFloat()
}

/** The stops showing: the one in the window, and one each side. */
private const val VISIBLE_STOPS = 3
private val STOP_HEIGHT = 36.dp
/** Room each side of a stop's name. */
private val STOP_PADDING = 6.dp
/** How far round the drum each stop is (about 46°): the next one shows at seven tenths, the one after is out of sight. */
internal const val STOP_ANGLE = 0.8
/** The faintest a stop gets, so a neighbour's name can still be read. */
private const val MIN_ALPHA = 0.25f
