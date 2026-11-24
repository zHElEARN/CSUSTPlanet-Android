package com.zhelearn.csustplanet.ui.features.grades

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.zhelearn.csustkit.GradeComponent
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

private val RingColors = listOf(
    Color(0xFF007AFF), Color(0xFF34C759), Color(0xFFFF9500), Color(0xFFAF52DE),
    Color(0xFFFF2D55), Color(0xFFFF3B30), Color(0xFFFFCC00), Color(0xFF32ADE6),
    Color(0xFF00C7BE), Color(0xFF5856D6), Color(0xFF30B0C7), Color(0xFFA2845E),
    Color(0xFF6CBE45), Color(0xFFFF6F61), Color(0xFF845EC2), Color(0xFFFFC75F),
    Color(0xFF008E9B), Color(0xFFFF9671), Color(0xFF00B4D8), Color(0xFFC34A36),
)

private const val PaleRingAlpha = 0.30f
private const val StartAngle = -90.0
private const val MaximumGap = 3.9

internal fun gradeRingColor(index: Int): Color = RingColors[index % RingColors.size]

@Composable
internal fun GradeDistributionRing(components: List<GradeComponent>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val diameter = size.minDimension.toDouble()
        if (components.isEmpty() || diameter <= 0) return@Canvas

        val thickness = diameter * 2 / 9
        val outerRadius = diameter / 2
        val innerRadius = outerRadius - thickness
        val ringCenter = center

        if (components.size == 1) {
            val progress = (components.single().grade / 100).coerceIn(0.0, 1.0)
            val color = gradeRingColor(0)
            drawCircle(
                color = color.copy(alpha = PaleRingAlpha),
                radius = (innerRadius + thickness / 2).toFloat(),
                style = Stroke(width = thickness.toFloat()),
            )
            val solidThickness = thickness * progress
            if (solidThickness > 0) {
                drawCircle(
                    color = color,
                    radius = (innerRadius + solidThickness / 2).toFloat(),
                    style = Stroke(width = solidThickness.toFloat()),
                )
            }
            return@Canvas
        }

        val totalWeight = components.sumOf { it.ratio.toDouble() }
        val minimumShare = 360.0 * components.minOf { it.ratio } / totalWeight
        val gap = minOf(MaximumGap, minimumShare * 0.4)
        val minimumCorner = diameter * 2 / 112
        var angle = StartAngle

        components.forEachIndexed { index, component ->
            val share = 360.0 * component.ratio / totalWeight
            val start = angle + gap / 2
            val span = share - gap
            angle += share

            // The angle represents weight. The solid layer grows outward with the score.
            val progress = (component.grade / 100).coerceIn(0.0, 1.0)
            val solidThickness = thickness * progress
            val solidRadius = innerRadius + solidThickness
            val paleLimit = cornerLimit(span, innerRadius, outerRadius)
            val solidLimit = cornerLimit(span, innerRadius, solidRadius)
            val paleCorner = minOf(thickness * 0.31, paleLimit)
            val innerCorner = if (solidThickness > 0) minOf(paleCorner, solidLimit) else paleCorner
            val color = gradeRingColor(index)

            drawPath(
                path = ringSector(ringCenter, innerRadius, outerRadius, start, span, innerCorner, paleCorner),
                color = color.copy(alpha = PaleRingAlpha),
            )
            if (solidThickness > 0) {
                val solidCorner = minOf(maxOf(solidThickness * 0.36, minimumCorner), solidLimit)
                drawPath(
                    path = ringSector(ringCenter, innerRadius, solidRadius, start, span, innerCorner, solidCorner),
                    color = color,
                )
            }
        }
    }
}

private fun cornerLimit(span: Double, innerRadius: Double, outerRadius: Double): Double {
    // Each end may use at most 42.5% of the sector, leaving both concentric arcs room.
    val sine = sin(Math.toRadians(minOf(span * 0.425, 45.0)))
    return minOf(
        (outerRadius - innerRadius) / 2,
        innerRadius * sine / (1 - sine),
        outerRadius * sine / (1 + sine),
    )
}

private fun ringSector(
    center: Offset,
    innerRadius: Double,
    outerRadius: Double,
    start: Double,
    span: Double,
    innerCorner: Double,
    outerCorner: Double,
): Path {
    val end = start + span
    val innerCornerCenterRadius = innerRadius + innerCorner
    val outerCornerCenterRadius = outerRadius - outerCorner
    // Each corner circle is tangent to both its concentric arc and the radial edge.
    val innerOffset = Math.toDegrees(asin(innerCorner / innerCornerCenterRadius))
    val outerOffset = Math.toDegrees(asin(outerCorner / outerCornerCenterRadius))

    // Follow the inner arc clockwise and the outer arc counterclockwise, joined by radial edges.
    val startPoint = center.polarPoint(start, innerCornerCenterRadius * cos(Math.toRadians(innerOffset)))
    return Path().apply {
        moveTo(startPoint.x, startPoint.y)
        arc(
            center.polarPoint(start + innerOffset, innerCornerCenterRadius),
            innerCorner, start - 90, innerOffset - 90,
        )
        arc(center, innerRadius, start + innerOffset, span - 2 * innerOffset)
        arc(
            center.polarPoint(end - innerOffset, innerCornerCenterRadius),
            innerCorner, end - innerOffset + 180, innerOffset - 90,
        )
        arc(
            center.polarPoint(end - outerOffset, outerCornerCenterRadius),
            outerCorner, end + 90, -90 - outerOffset,
        )
        arc(center, outerRadius, end - outerOffset, 2 * outerOffset - span)
        arc(
            center.polarPoint(start + outerOffset, outerCornerCenterRadius),
            outerCorner, start + outerOffset, -90 - outerOffset,
        )
        close()
    }
}

private fun Offset.polarPoint(angle: Double, radius: Double): Offset {
    val radians = Math.toRadians(angle)
    return this + Offset((radius * cos(radians)).toFloat(), (radius * sin(radians)).toFloat())
}

private fun Path.arc(center: Offset, radius: Double, start: Double, sweep: Double) {
    arcTo(
        rect = Rect(center, radius.toFloat()),
        startAngleDegrees = start.toFloat(),
        sweepAngleDegrees = sweep.toFloat(),
        forceMoveTo = false,
    )
}
