package com.rainbowdev.pocket.design.hints

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.rainbowdev.pocket.design.R
import kotlin.math.roundToInt

/**
 * Drawn over the host, at [target] (the host's pixels): a frame round the
 * target, plus the hint's gesture when [showGesture]: a hand (Material
 * Symbols touch_app / swipe_vertical / pinch) tapping, holding, sliding or
 * pinching.
 */
@Composable
internal fun HintGestureLayer(spec: HintSpec, target: HintRect, modifier: Modifier = Modifier, showGesture: Boolean = true) {
    val accent = spec.accent()
    val gesture = if (showGesture) spec.gesture else HintGesture.NONE
    val transition = rememberInfiniteTransition(label = "hint")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_200, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse"
    )
    val swing by transition.animateFloat(
        initialValue = 0.1f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(1_400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "swing"
    )
    Canvas(modifier.fillMaxSize()) {
        val inset = 2.dp.toPx()
        drawRoundRect(
            color = accent.copy(alpha = 0.8f),
            topLeft = Offset(target.left + inset, target.top + inset),
            size = Size((target.width - inset * 2).coerceAtLeast(1f), (target.height - inset * 2).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(6.dp.toPx()),
            style = Stroke(width = 2.dp.toPx())
        )
        if (gesture == HintGesture.TAP) {
            val base = maxOf(target.width, target.height) / 2f
            drawCircle(
                color = accent.copy(alpha = (1f - pulse) * 0.9f),
                radius = base + pulse * 24.dp.toPx(),
                center = Offset(target.centerX, target.centerY),
                style = Stroke(width = 3.dp.toPx())
            )
        }
        // A ring round the fingertip filling as the press is held, like a long press's progress.
        if (gesture == HintGesture.HOLD) {
            val radius = HOLD_RING_RADIUS.toPx()
            drawArc(
                color = accent.copy(alpha = 0.9f),
                startAngle = -90f,
                sweepAngle = 360f * pulse,
                useCenter = false,
                topLeft = Offset(target.centerX - radius, target.centerY - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = 3.dp.toPx())
            )
        }
    }
    when (gesture) {
        HintGesture.NONE -> Unit
        // Presses in time with the ring: smallest as each ring starts.
        HintGesture.TAP -> Hand(R.drawable.hint_hand_tap, target.centerX, target.centerY, scale = 0.86f + 0.14f * pulse)
        // Pressed the whole time the ring fills.
        HintGesture.HOLD -> Hand(R.drawable.hint_hand_tap, target.centerX, target.centerY, scale = 0.86f)
        HintGesture.SLIDE_VERTICAL -> Hand(R.drawable.hint_hand_swipe, target.centerX, target.top + target.height * swing)
        HintGesture.PINCH -> Hand(R.drawable.hint_hand_pinch, target.centerX, target.centerY, scale = 0.8f + 0.4f * swing)
        // From the target's middle to well past its left edge, again and again.
        HintGesture.DRAG_LEFT -> {
            val reach = with(LocalDensity.current) { DRAG_REACH.toPx() }
            val from = target.centerX
            val to = (target.left - reach).coerceAtLeast(0f)
            Hand(R.drawable.hint_hand_tap, from + (to - from) * pulse, target.centerY)
        }
        // From the target's middle up and to the right, fading out as a flicked word does.
        HintGesture.FLICK -> {
            val reach = with(LocalDensity.current) { FLICK_REACH.toPx() }
            Hand(
                R.drawable.hint_hand_tap,
                target.centerX + reach * pulse,
                (target.centerY - reach * pulse).coerceAtLeast(0f),
                alpha = 1f - pulse
            )
        }
    }
}

/**
 * A white hand, its fingertip at ([x], [y]) (host pixels). The icons'
 * fingertip is near the top, a little left of centre (touch_app's is at
 * 340, 200 of 960), so the icon sits below and right of the point.
 */
@Composable
private fun Hand(icon: Int, x: Float, y: Float, scale: Float = 1f, alpha: Float = 1f) {
    val sizePx = with(LocalDensity.current) { HAND_SIZE.toPx() }
    Box(
        Modifier
            .offset { IntOffset((x - sizePx * TIP_X).roundToInt(), (y - sizePx * TIP_Y).roundToInt()) }
            .size(HAND_SIZE)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
                transformOrigin = TransformOrigin(TIP_X, TIP_Y)
            }
    ) {
        // A dark copy just below, so the white hand shows on any background.
        Icon(
            painterResource(icon), contentDescription = null, tint = Color.Black.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxSize().offset(1.5.dp, 1.5.dp)
        )
        Icon(painterResource(icon), contentDescription = null, tint = Color.White, modifier = Modifier.fillMaxSize())
    }
}

private val HAND_SIZE = 44.dp
/** The most a hand is scaled up (PINCH's 0.8 + 0.4). */
private const val HAND_MAX_SCALE = 1.2f

/**
 * Where [gesture]'s hand is drawn on [target] (host pixels), at its biggest,
 * for a bubble to keep clear of; null when there's no hand or it moves
 * over the whole target. TAP, HOLD, PINCH, DRAG_LEFT and FLICK start at the middle.
 */
internal fun handZone(gesture: HintGesture, target: HintRect, density: Float): HintRect? {
    if (gesture != HintGesture.TAP && gesture != HintGesture.HOLD && gesture != HintGesture.PINCH &&
        gesture != HintGesture.DRAG_LEFT && gesture != HintGesture.FLICK) return null
    val s = HAND_SIZE.value * density * HAND_MAX_SCALE
    return HintRect(
        target.centerX - s * TIP_X,
        target.centerY - s * TIP_Y,
        target.centerX + s * (1f - TIP_X),
        target.centerY + s * (1f - TIP_Y)
    )
}
/** HOLD's ring, round the fingertip. */
private val HOLD_RING_RADIUS = 20.dp
/** How far past the target's left edge DRAG_LEFT's hand goes. */
private val DRAG_REACH = 80.dp
/** How far up and right FLICK's hand goes. */
private val FLICK_REACH = 48.dp
private const val TIP_X = 340f / 960f
private const val TIP_Y = 200f / 960f
