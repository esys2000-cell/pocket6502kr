package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.KeyboardLayout

/**
 * Auto-arrange result for [arrangeSide].
 */
sealed class ArrangeResult {
    data class Applied(val profile: CustomInputProfile) : ArrangeResult()
    data class Overflow(
        val message: String =
            "Not enough space to auto-arrange. Remove controls first."
    ) : ArrangeResult()
}

private const val ARRANGE_KEY_SIZE = 4f
private const val ARRANGE_PADDLE_SIZE = 4f
private const val ARRANGE_PRIMITIVE_SIZE = 9f

/**
 * Force-resize and reflow all controls on [side] per the LAYOUT tools design.
 * Controls on the opposite side are left unchanged.
 */
fun arrangeSide(profile: CustomInputProfile, side: CustomSide, family: KeyboardLayout): ArrangeResult {
    val sideControls = profile.controls.filter { it.side == side }
    if (sideControls.isEmpty()) return ArrangeResult.Applied(profile)

    val keys = sideControls
        .mapNotNull { control -> (control.settings as? ControlSettings.Key)?.let { control to it } }
        .sortedWith(
            compareBy<Pair<CustomControl, ControlSettings.Key>> { (_, key) ->
                if (family.actions.metadata(key.action)?.belongsInSpecialPalette != false) 1 else 0
            }.thenBy { (_, key) -> key.action.uppercase() }
                .thenBy { (control, _) -> control.id }
        )
        .map { (control, _) -> control.withArrangeSize(ARRANGE_KEY_SIZE) }

    val paddles = sideControls
        .mapNotNull { control -> (control.settings as? ControlSettings.PaddleButton)?.let { control to it.index } }
        .sortedWith(compareBy({ (_, index) -> index }, { (control, _) -> control.id }))
        .map { (control, _) -> control.withArrangeSize(ARRANGE_PADDLE_SIZE) }

    // Deterministic order: d-pad then joystick (design: order between them doesn't matter).
    val dedicated = sideControls
        .filter {
            it.type == CustomControlType.DPAD || it.type == CustomControlType.JOYSTICK
        }
        .sortedBy {
            when (it.type) {
                CustomControlType.DPAD -> 0
                CustomControlType.JOYSTICK -> 1
                else -> 2
            }
        }
        .map { it.withArrangeSize(ARRANGE_PRIMITIVE_SIZE) }

    // Stacked under them at the size they were made: a device control's shape is the user's choice.
    val deviceControls = sideControls.filter { it.type.input != null }.sortedBy { it.type.ordinal }

    val stripWidth = profile.widthUnits
    val snap = profile.snapUnits
    var x = 0f
    var y = 0f
    var rowHeight = 0f
    val placed = mutableListOf<CustomControl>()

    for (control in keys + paddles) {
        val w = control.bounds.width
        val h = control.bounds.height
        if (x + w > stripWidth + 0.001f) {
            x = 0f
            y += rowHeight
            rowHeight = 0f
        }
        placed += control.copy(
            bounds = LogicalBounds(x, y, w, h).snapped(snap)
        )
        x += w
        rowHeight = maxOf(rowHeight, h)
    }

    if (x > 0.001f) {
        y += rowHeight
    }

    for (control in dedicated + deviceControls) {
        val w = control.bounds.width
        val h = control.bounds.height
        val centeredX = ((stripWidth - w) / 2f)
        placed += control.copy(
            bounds = LogicalBounds(centeredX, y, w, h).snapped(snap)
        )
        y += h
    }

    if (y > profile.heightUnits + 0.001f) {
        return ArrangeResult.Overflow()
    }

    // Also guard if a snapped dedicated control extends past the bottom.
    val maxBottom = placed.maxOfOrNull { it.bounds.y + it.bounds.height } ?: 0f
    if (maxBottom > profile.heightUnits + 0.001f) {
        return ArrangeResult.Overflow()
    }

    val byId = placed.associateBy { it.id }
    val nextControls = profile.controls.map { control ->
        byId[control.id] ?: control
    }
    return ArrangeResult.Applied(profile.copy(controls = nextControls))
}

private fun CustomControl.withArrangeSize(size: Float): CustomControl =
    copy(bounds = bounds.copy(width = size, height = size))
