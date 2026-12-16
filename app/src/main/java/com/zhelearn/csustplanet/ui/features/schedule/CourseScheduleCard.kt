package com.zhelearn.csustplanet.ui.features.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhelearn.csustplanet.data.schedule.CourseScheduleDisplaySettings
import com.zhelearn.csustplanet.data.schedule.CourseScheduleFontWeight
import com.zhelearn.csustplanet.data.schedule.CourseScheduleTextStyle
import kotlin.math.ceil

private fun CourseScheduleFontWeight.toComposeFontWeight(): FontWeight = when (this) {
    CourseScheduleFontWeight.Regular -> FontWeight.Normal
    CourseScheduleFontWeight.Medium -> FontWeight.Medium
    CourseScheduleFontWeight.SemiBold -> FontWeight.SemiBold
    CourseScheduleFontWeight.Bold -> FontWeight.Bold
}

private fun TextStyle.applyScheduleStyle(
    style: CourseScheduleTextStyle,
    alpha: Float,
): TextStyle = copy(
    color = Color.White.copy(alpha = alpha),
    fontSize = style.fontSizeSp.sp,
    lineHeight = (style.fontSizeSp + 2).sp,
    fontWeight = style.weight.toComposeFontWeight(),
)

private fun TextLayoutResult.fitLines(availableHeightPx: Int): Pair<Int, Int> {
    var lines = 0
    var height = 0
    for (line in 0 until lineCount) {
        val bottom = ceil(getLineBottom(line)).toInt()
        if (bottom <= availableHeightPx) {
            lines = line + 1
            height = bottom
        } else {
            break
        }
    }
    return lines to height
}

@Composable
internal fun CourseScheduleCard(
    courseName: String,
    classroom: String?,
    teacher: String?,
    color: Color,
    displaySettings: CourseScheduleDisplaySettings,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val classroomText = classroom
        ?.takeIf { displaySettings.isClassroomVisible && it.isNotEmpty() }
        ?.let { "@$it" }
    val teacherText = teacher
        ?.takeIf { displaySettings.isTeacherVisible && it.isNotEmpty() }

    val baseStyle = LocalTextStyle.current
    val nameStyle = baseStyle.applyScheduleStyle(displaySettings.courseName, alpha = 1f)
    val classroomStyle = baseStyle.applyScheduleStyle(displaySettings.classroom, alpha = 0.95f)
    val teacherStyle = baseStyle.applyScheduleStyle(displaySettings.teacher, alpha = 0.9f)
    val textMeasurer = rememberTextMeasurer()

    BoxWithConstraints(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(color)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(3.dp),
    ) {
        val maxWidth = constraints.maxWidth
        val maxHeight = constraints.maxHeight
        if (maxWidth <= 0 || maxHeight <= 0) return@BoxWithConstraints

        val spacingPx = with(LocalDensity.current) { 1.dp.roundToPx() }
        val widthConstraints = Constraints(maxWidth = maxWidth)

        fun measureText(text: String, style: TextStyle, userMaxLines: Int): TextLayoutResult =
            textMeasurer.measure(
                text = text,
                style = style,
                overflow = TextOverflow.Ellipsis,
                maxLines = if (userMaxLines > 0) userMaxLines else Int.MAX_VALUE,
                constraints = widthConstraints,
            )

        // Priority: classroom > courseName > teacher, while reserving at least 1 line for courseName.
        val nameResult = courseName.takeIf { it.isNotEmpty() }
            ?.let { measureText(it, nameStyle, displaySettings.courseName.maxLines) }
        val nameOneLineHeight = nameResult?.let { ceil(it.getLineBottom(0)).toInt() } ?: 0

        val (classroomLines, classroomHeight) = if (classroomText != null) {
            val budget = if (nameOneLineHeight > 0) maxHeight - nameOneLineHeight - spacingPx else maxHeight
            if (budget > 0) {
                measureText(classroomText, classroomStyle, displaySettings.classroom.maxLines).fitLines(budget)
            } else {
                0 to 0
            }
        } else {
            0 to 0
        }

        val nameBudget = maxHeight - if (classroomLines > 0) classroomHeight + spacingPx else 0
        var (nameLines, nameHeight) = nameResult?.fitLines(nameBudget) ?: (0 to 0)
        if (nameLines == 0 && nameResult != null) {
            nameLines = 1
            nameHeight = nameOneLineHeight.coerceAtMost(maxHeight)
        }

        val teacherLines = if (teacherText != null) {
            val usedHeight = nameHeight + classroomHeight +
                if (nameLines > 0 && classroomLines > 0) spacingPx else 0
            val teacherBudget = maxHeight - usedHeight - if (usedHeight > 0) spacingPx else 0
            if (teacherBudget > 0) {
                measureText(teacherText, teacherStyle, displaySettings.teacher.maxLines).fitLines(teacherBudget).first
            } else {
                0
            }
        } else {
            0
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            if (nameLines > 0) {
                Text(text = courseName, style = nameStyle, maxLines = nameLines, overflow = TextOverflow.Ellipsis)
            }
            if (classroomText != null && classroomLines > 0) {
                Text(text = classroomText, style = classroomStyle, maxLines = classroomLines, overflow = TextOverflow.Ellipsis)
            }
            if (teacherText != null && teacherLines > 0) {
                Text(text = teacherText, style = teacherStyle, maxLines = teacherLines, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
