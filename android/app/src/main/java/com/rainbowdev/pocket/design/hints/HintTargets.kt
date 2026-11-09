package com.rainbowdev.pocket.design.hints

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

/** Where each tagged [HintTarget] is on screen now (window pixels). */
class HintTargets {
    private val rects = mutableStateMapOf<HintTarget, HintRect>()

    operator fun get(target: HintTarget): HintRect? = rects[target]

    fun onScreen(): Set<HintTarget> = rects.keys.toSet()

    internal fun put(target: HintTarget, rect: HintRect?) {
        if (rect == null) rects.remove(target) else if (rects[target] != rect) rects[target] = rect
    }
}

/** Provided by [HintHost]; null outside it (previews, tests), where tags do nothing. */
val LocalHintTargets = staticCompositionLocalOf<HintTargets?> { null }

/**
 * Tags this as [target], so a hint can point at it. It only reports where it
 * is; it changes nothing about how it looks or what it does. Off screen (or
 * zero size, like a strip with no room) it counts as not there; so does
 * anything with [enabled] false (e.g. SELECT with only a few saves).
 */
fun Modifier.hintTarget(target: HintTarget, enabled: Boolean = true): Modifier = if (!enabled) this else this.then(tag(target))

private fun tag(target: HintTarget): Modifier = Modifier.composed {
    val targets = LocalHintTargets.current ?: return@composed Modifier
    DisposableEffect(targets, target) {
        onDispose { targets.put(target, null) }
    }
    Modifier.onGloballyPositioned { coordinates ->
        val box = coordinates.boundsInWindow()
        targets.put(
            target,
            if (box.width >= 1f && box.height >= 1f) HintRect(box.left, box.top, box.right, box.bottom) else null
        )
    }
}
