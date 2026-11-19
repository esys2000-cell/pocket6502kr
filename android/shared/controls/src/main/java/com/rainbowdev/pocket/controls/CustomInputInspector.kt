package com.rainbowdev.pocket.controls

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.design.components.PocketSlider
import com.rainbowdev.pocket.design.components.PocketSliderDefaults
import com.rainbowdev.pocket.design.components.blockTouchesBehind
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.input.TouchpadFeel
import com.rainbowdev.pocket.input.Turbo
import kotlin.math.roundToInt

// The editor's inspector: settings for the selected joystick, D-pad or touchpad.

/** A locked switch's warning blinks with this half-period. */
private const val LOCKED_BLINK_MS = 120


@Composable
internal fun JoystickSettingsPanel(
    shape: JoystickShape,
    onShapeChange: (JoystickShape) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier
) {
    Column(
        modifier = modifier
            .background(Color.Black)
            .blockTouchesBehind()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SettingsPanelHeader("JOYSTICK SETTINGS", onDone)
        Spacer(Modifier.height(4.dp))
        JoystickTuning(shape, onShapeChange)
        Spacer(Modifier.weight(1f))
    }
}

/**
 * Dead zone, sensitivity and feel sliders: the touch joystick's settings
 * panel and a controller stick's (CONTROLLER view) share them.
 */
@Composable
internal fun JoystickTuning(shape: JoystickShape, onChange: (JoystickShape) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TuningSlider(
            title = "DEAD ZONE",
            value = shape.deadZone,
            range = JoystickShape.DEAD_ZONE,
            shown = "${(shape.deadZone * 100).toInt()}%",
            onChange = { onChange(shape.copy(deadZone = it)) }
        )
        TuningSlider(
            title = "SENSITIVITY",
            value = shape.sensitivity,
            range = JoystickShape.SENSITIVITY,
            shown = "×${"%.1f".format(shape.sensitivity)}",
            onChange = { onChange(shape.copy(sensitivity = it)) }
        )
        TuningSlider(
            title = "FEEL",
            value = shape.responseCurve,
            range = JoystickShape.RESPONSE_CURVE,
            shown = when {
                shape.responseCurve < 0.65f -> "SNAPPY"
                shape.responseCurve > 1.5f -> "PRECISE"
                else -> "LINEAR"
            },
            shownWidth = 52.dp,
            onChange = { onChange(shape.copy(responseCurve = it)) }
        )
    }
}

/** A strip touchpad's sensitivity and acceleration (the picture's own touchpad has none). */
@Composable
internal fun TouchpadSettingsPanel(
    feel: TouchpadFeel,
    onFeelChange: (TouchpadFeel) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier
) {
    Column(
        modifier = modifier
            .background(Color.Black)
            .blockTouchesBehind()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SettingsPanelHeader("TOUCHPAD SETTINGS", onDone)
        Spacer(Modifier.height(4.dp))
        TuningSlider(
            title = "SENSITIVITY",
            value = feel.sensitivity,
            range = TouchpadFeel.SENSITIVITY,
            shown = "×${"%.1f".format(feel.sensitivity)}",
            onChange = { onFeelChange(feel.copy(sensitivity = it)) }
        )
        TuningSlider(
            title = "ACCELERATION",
            value = feel.acceleration,
            range = TouchpadFeel.ACCELERATION,
            steps = ((TouchpadFeel.ACCELERATION.endInclusive - TouchpadFeel.ACCELERATION.start) /
                TouchpadFeel.ACCELERATION_STEP).roundToInt() - 1,
            shown = if (feel.acceleration <= TouchpadFeel.ACCELERATION.start) "OFF" else "×${"%.1f".format(feel.acceleration)}",
            onChange = { onFeelChange(feel.copy(acceleration = it)) }
        )
        Text(
            "Sensitivity: how far the pointer moves for a slow finger. " +
                "Acceleration: how much further a fast swipe throws it. OFF moves it 1:1.",
            color = Color.White.copy(alpha = 0.6f),
            fontFamily = PocketTheme.fontFamily,
            fontSize = 9.sp
        )
        Spacer(Modifier.weight(1f))
    }
}

/** A settings panel's title and its DONE button. */
@Composable
private fun SettingsPanelHeader(title: String, onDone: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = PocketTheme.colors.Phosphor,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            "DONE",
            color = PocketTheme.colors.Phosphor,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .background(PocketTheme.colors.DarkPanel, RoundedCornerShape(4.dp))
                .border(1.dp, PocketTheme.colors.Phosphor, RoundedCornerShape(4.dp))
                .clickable { onDone() }
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

/** A setting's amber [title] over its slider (smooth, or with [steps] stops between the ends), with the value as [shown] beside it. */
@Composable
private fun TuningSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    shown: String,
    onChange: (Float) -> Unit,
    steps: Int = 0,
    shownWidth: Dp = 36.dp
) {
    Text(
        title,
        color = PocketTheme.colors.Amber,
        fontFamily = PocketTheme.fontFamily,
        fontSize = 10.sp
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        PocketSlider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = PocketSliderDefaults.colors(
                thumb = PocketTheme.colors.Phosphor,
                activeTrack = PocketTheme.colors.Phosphor,
                inactiveTrack = PocketTheme.colors.EditorBorder
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            shown,
            color = Color.White,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 10.sp,
            modifier = Modifier.width(shownWidth)
        )
    }
}

/**
 * A fire button's TURBO: off, the fire held for as long as the button is;
 * or on, the fire pressed again and again at its RATE while it's held.
 */
@Composable
internal fun FireSettingsPanel(
    button: ControlSettings.PaddleButton,
    onButtonChange: (ControlSettings.PaddleButton) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier
) {
    val turbo = button.turbo
    Column(
        modifier = modifier
            .background(Color.Black)
            .blockTouchesBehind()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SettingsPanelHeader("FIRE SETTINGS", onDone)
        SettingSwitch(
            title = "TURBO",
            detail = if (turbo != null) {
                "While held, the button fires again and again by itself."
            } else {
                "The fire is held down for as long as the button is."
            },
            checked = turbo != null,
            enabled = true,
            onToggle = { on -> onButtonChange(button.copy(turbo = if (on) Turbo() else null)) },
            onLockedTap = {}
        )
        if (turbo != null) {
            TuningSlider(
                title = "RATE",
                value = turbo.pressesPerSecond.toFloat(),
                range = Turbo.RATES.first.toFloat()..Turbo.RATES.last.toFloat(),
                steps = Turbo.RATES.last - Turbo.RATES.first - 1,
                shown = "${turbo.pressesPerSecond}/S",
                onChange = { onButtonChange(button.copy(turbo = Turbo(it.roundToInt()))) }
            )
        }
        Text(
            "Rate: presses a second. Some games miss presses that come too fast; " +
                "if shots stop coming, turn it down.",
            color = Color.White.copy(alpha = 0.6f),
            fontFamily = PocketTheme.fontFamily,
            fontSize = 9.sp
        )
    }
}

/**
 * The D-pad's two centre-key settings. They only matter when a key is in
 * the middle; otherwise they're shown dimmed and can't be changed.
 */
@Composable
internal fun DpadSettingsPanel(
    dpad: ControlSettings.Dpad,
    onDpadChange: (ControlSettings.Dpad) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier
) {
    val centreKey = dpad.assignments[DpadSector.CENTRE]
    Column(
        modifier = modifier
            .background(Color.Black)
            .blockTouchesBehind()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SettingsPanelHeader("D-PAD SETTINGS", onDone)

        // Tapping a locked switch blinks this, so it's clear why nothing happened.
        var blinkWarning by remember { mutableStateOf(0) }
        val warningAlpha = remember { Animatable(1f) }
        LaunchedEffect(blinkWarning) {
            if (blinkWarning > 0) {
                repeat(3) {
                    warningAlpha.animateTo(0.2f, tween(LOCKED_BLINK_MS))
                    warningAlpha.animateTo(1f, tween(LOCKED_BLINK_MS))
                }
            }
        }
        if (centreKey == null) {
            Text(
                "NO KEY IN THE MIDDLE.\nDRAG A KEY ONTO THE D-PAD'S CENTRE FIRST, THEN COME BACK HERE.",
                color = PocketTheme.colors.Amber,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(warningAlpha.value)
                    .border(2.dp, PocketTheme.colors.Amber, RoundedCornerShape(4.dp))
                    .padding(8.dp)
            )
        } else {
            Text(
                "CENTRE KEY: ${KeyActionRegistry.displayLabel(centreKey)}",
                color = PocketTheme.colors.Amber,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 10.sp
            )
        }
        SettingSwitch(
            title = "PRESS ON LIFT",
            detail = if (dpad.centreOnLift) {
                "Letting go presses the centre key once. Great for games with a stop key."
            } else {
                "Letting go does not press the centre key."
            },
            checked = dpad.centreOnLift,
            enabled = centreKey != null,
            onToggle = { onDpadChange(dpad.copy(centreOnLift = it)) },
            onLockedTap = { blinkWarning++ }
        )
        SettingSwitch(
            title = "PRESS WHEN SLIDING IN",
            detail = if (dpad.centreOnSlide) {
                "Sliding into the middle presses the centre key."
            } else {
                "Sliding into the middle does not press the centre key."
            },
            checked = dpad.centreOnSlide,
            enabled = centreKey != null,
            onToggle = { onDpadChange(dpad.copy(centreOnSlide = it)) },
            onLockedTap = { blinkWarning++ }
        )
        Text(
            "Tapping the middle always presses the centre key. If both of the " +
                "above settings are OFF, the centre key is only pressed when you tap it.",
            color = Color.White.copy(alpha = 0.6f),
            fontFamily = PocketTheme.fontFamily,
            fontSize = 9.sp
        )
    }
}

/** A settings panel's ON / OFF row; one not [enabled] shows LOCKED, and a tap on it calls [onLockedTap]. */
@Composable
private fun SettingSwitch(
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onLockedTap: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { if (enabled) onToggle(!checked) else onLockedTap() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).alpha(if (enabled) 1f else 0.4f)) {
            Text(
                title,
                color = Color.White,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                detail,
                color = Color.White.copy(alpha = 0.6f),
                fontFamily = PocketTheme.fontFamily,
                fontSize = 9.sp
            )
        }
        Text(
            when {
                !enabled -> "LOCKED"
                checked -> "ON"
                else -> "OFF"
            },
            color = if (enabled && checked) Color.Black else if (enabled) PocketTheme.colors.Phosphor else Color.Gray,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .padding(start = 8.dp)
                .background(
                    if (enabled && checked) PocketTheme.colors.Phosphor else PocketTheme.colors.DarkPanel,
                    RoundedCornerShape(4.dp)
                )
                .border(1.dp, if (enabled) PocketTheme.colors.Phosphor else Color.Gray, RoundedCornerShape(4.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
