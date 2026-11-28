package com.zhelearn.csustplanet.ui.features.grades

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

private val LightGradeColors = GradeColors(
    low = Color(0xFFD01331),
    middle = Color(0xFF965B00),
    high = Color(0xFF007B37),
    credits = Color(0xFF005AC5),
    courseCount = Color(0xFF7534C7),
)

private val DarkGradeColors = GradeColors(
    low = Color(0xFFFF706B),
    middle = Color(0xFFFFC400),
    high = Color(0xFF29E66A),
    credits = Color(0xFF439AFF),
    courseCount = Color(0xFFC17AFF),
)

internal class GradeColors(
    private val low: Color,
    private val middle: Color,
    private val high: Color,
    val credits: Color,
    val courseCount: Color,
) {
    fun score(value: Double): Color = colorFor(value, 60.0, 78.0, 90.0)

    fun point(value: Double): Color = colorFor(value, 1.0, 3.0, 4.0)

    private fun colorFor(value: Double, passing: Double, midpoint: Double, excellent: Double): Color =
        when {
            value < passing -> low
            value < midpoint -> lerp(low, middle, ((value - passing) / (midpoint - passing)).toFloat())
            value < excellent -> lerp(middle, high, ((value - midpoint) / (excellent - midpoint)).toFloat())
            else -> high
        }
}

internal fun gradeColors(darkTheme: Boolean): GradeColors =
    if (darkTheme) DarkGradeColors else LightGradeColors

@Composable
internal fun gradeColors(): GradeColors =
    gradeColors(darkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f)
