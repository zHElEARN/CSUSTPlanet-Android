package com.zhelearn.csustplanet.ui.features.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val rowHeight = 46.dp
private val headerHeight = 36.dp

@Composable
internal fun CalendarTableView(table: CalendarTable, modifier: Modifier = Modifier) {
    var showNotes by remember { mutableStateOf(true) }
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxWidth().pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (awaitLongPressOrCancellation(down.id) != null) {
                showNotes = false
                try { waitForUpOrCancellation() } finally { showNotes = true }
            }
        }
    }) {
        Row(Modifier.fillMaxWidth().background(scheme.surfaceContainerLow)) {
            Column(Modifier.weight(0.12f)) {
                HeaderCell("周")
                table.weekSpans.forEach { span -> SpanCell(span, rowHeight * span.rows, isWeek = true) }
            }
            Column(Modifier.weight(0.12f)) {
                HeaderCell("月")
                table.monthSpans.forEach { span -> SpanCell(span, rowHeight * span.rows, isWeek = false) }
            }
            listOf("日", "一", "二", "三", "四", "五", "六").forEachIndexed { column, day ->
                Column(Modifier.weight(0.76f / 7)) {
                    HeaderCell(day)
                    table.weeks.forEachIndexed { row, week -> DayCell(table, row, column, week) }
                }
            }
        }
        AnimatedVisibility(
            visible = showNotes,
            enter = fadeIn(animationSpec = tween(200, easing = FastOutSlowInEasing)),
            exit = fadeOut(animationSpec = tween(200, easing = FastOutSlowInEasing)),
        ) {
            Column(Modifier.fillMaxWidth().padding(top = headerHeight)) {
                table.notes.forEach { note ->
                    Box(Modifier.fillMaxWidth().height(rowHeight).padding(start = 40.dp, end = 8.dp), contentAlignment = Alignment.CenterEnd) {
                        if (note.isNotEmpty()) Surface(shape = CircleShape, color = scheme.surfaceContainerHighest.copy(alpha = 0.94f)) {
                            Text(note, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().height(headerHeight).background(scheme.surfaceContainerHighest).cellBorders(), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun SpanCell(span: CalendarSpan, height: Dp, isWeek: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val background = when {
        span.custom -> scheme.primary.copy(alpha = 0.12f)
        !isWeek -> scheme.surfaceContainerHighest.copy(alpha = 0.5f)
        else -> Color.Transparent
    }
    Box(Modifier.fillMaxWidth().height(height).background(background).cellBorders(), contentAlignment = Alignment.Center) {
        Text(span.text, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
            fontWeight = if (span.custom) FontWeight.Bold else FontWeight.Normal,
            color = if (span.custom) scheme.primary else scheme.onSurfaceVariant)
    }
}

@Composable
private fun DayCell(table: CalendarTable, row: Int, column: Int, week: CalendarWeek) {
    val date = week.days[column]
    val month = date.year * 12 + date.monthValue
    fun monthAt(r: Int, c: Int): Int? = table.weeks.getOrNull(r)?.days?.getOrNull(c)?.let { it.year * 12 + it.monthValue }
    val top = monthAt(row - 1, column) != month
    val bottom = monthAt(row + 1, column) != month
    val left = monthAt(row, column - 1) != month
    val right = monthAt(row, column + 1) != month
    val topLeft = !top && !left && monthAt(row - 1, column - 1)?.let { it != month } == true
    val topRight = !top && !right && monthAt(row - 1, column + 1)?.let { it != month } == true
    val bottomLeft = !bottom && !left && monthAt(row + 1, column - 1)?.let { it != month } == true
    val bottomRight = !bottom && !right && monthAt(row + 1, column + 1)?.let { it != month } == true
    val primary = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
    Box(Modifier.fillMaxWidth().height(rowHeight).cellBorders().drawBehind {
        val width = 1.5.dp.toPx()
        if (top) drawLine(primary, Offset(0f, width / 2), Offset(size.width, width / 2), width)
        if (bottom) drawLine(primary, Offset(0f, size.height - width / 2), Offset(size.width, size.height - width / 2), width)
        if (left) drawLine(primary, Offset(width / 2, 0f), Offset(width / 2, size.height), width)
        if (right) drawLine(primary, Offset(size.width - width / 2, 0f), Offset(size.width - width / 2, size.height), width)
        if (topLeft) drawRect(primary, Offset.Zero, androidx.compose.ui.geometry.Size(width, width))
        if (topRight) drawRect(primary, Offset(size.width - width, 0f), androidx.compose.ui.geometry.Size(width, width))
        if (bottomLeft) drawRect(primary, Offset(0f, size.height - width), androidx.compose.ui.geometry.Size(width, width))
        if (bottomRight) drawRect(primary, Offset(size.width - width, size.height - width), androidx.compose.ui.geometry.Size(width, width))
    }, contentAlignment = Alignment.Center) {
        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.bodySmall,
            color = if (column == 0 || column == 6) MaterialTheme.colorScheme.error.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurface,
            maxLines = 1)
    }
}

@Composable
private fun Modifier.cellBorders(): Modifier {
    val color = MaterialTheme.colorScheme.outlineVariant
    return drawBehind {
        val width = 0.5.dp.toPx()
        drawLine(color, Offset(0f, size.height - width / 2), Offset(size.width, size.height - width / 2), width)
        drawLine(color, Offset(size.width - width / 2, 0f), Offset(size.width - width / 2, size.height), width)
    }
}
