package com.rainbowdev.pocket.controls

/**
 * Computes a new profile after applying a group-move offset to anchored controls.
 *
 * [anchors] holds the original bounds of each grouped control at drag start.
 * [totalDx]/[totalDy] is the raw cumulative offset from the gesture (in logical units).
 * The offset is clamped so no grouped control exceeds strip bounds, then each control
 * is repositioned from its anchor and snapped to the grid.
 *
 * Returns null when anchors are empty (nothing to move).
 */
fun applyMoveOffset(
    profile: CustomInputProfile,
    anchors: Map<String, LogicalBounds>,
    totalDx: Float,
    totalDy: Float
): CustomInputProfile? {
    if (anchors.isEmpty()) return null
    val grouped = profile.controls.filter { it.id in anchors }
    if (grouped.isEmpty()) return null

    val maxDx = grouped.minOf {
        profile.widthUnits - anchors.getValue(it.id).x - anchors.getValue(it.id).width
    }
    val minDx = grouped.maxOf { -anchors.getValue(it.id).x }
    val maxDy = grouped.minOf {
        profile.heightUnits - anchors.getValue(it.id).y - anchors.getValue(it.id).height
    }
    val minDy = grouped.maxOf { -anchors.getValue(it.id).y }

    val clampedDx = totalDx.coerceIn(minDx, maxDx)
    val clampedDy = totalDy.coerceIn(minDy, maxDy)
    val snap = profile.snapUnits
    val movedIds = anchors.keys

    val nextControls = profile.controls.map { control ->
        if (control.id in movedIds) {
            val anchor = anchors.getValue(control.id)
            control.copy(
                bounds = LogicalBounds(
                    x = anchor.x + clampedDx,
                    y = anchor.y + clampedDy,
                    width = anchor.width,
                    height = anchor.height
                ).snapped(snap)
            )
        } else control
    }
    return profile.copy(controls = nextControls)
}
