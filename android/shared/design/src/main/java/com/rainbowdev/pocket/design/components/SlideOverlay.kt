package com.rainbowdev.pocket.design.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

@Composable
fun SlideOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { -it }),
        exit = slideOutVertically(targetOffsetY = { -it }),
        modifier = modifier
    ) {
        content()
    }
}

@Composable
fun <T : Any> SlideOverlay(
    target: T?,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit
) {
    val last = remember { mutableStateOf(target) }
    if (target != null) last.value = target
    AnimatedVisibility(
        visible = target != null,
        enter = slideInVertically(initialOffsetY = { -it }),
        exit = slideOutVertically(targetOffsetY = { -it }),
        modifier = modifier
    ) {
        last.value?.let { content(it) }
    }
}
