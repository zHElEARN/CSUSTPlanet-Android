package com.zhelearn.csustplanet.widget.chaoxing

import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import com.zhelearn.csustkit.ChaoxingAssignment
import com.zhelearn.csustplanet.CSUSTPlanetApplication
import com.zhelearn.csustplanet.MainActivity
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.cache.Cached
import com.zhelearn.csustplanet.ui.components.RelativeDateStyle
import com.zhelearn.csustplanet.ui.components.relativeDateText
import com.zhelearn.csustplanet.ui.features.chaoxing.actionableAssignmentsSortedByDeadline
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first

internal const val OPEN_CHAOXING_ASSIGNMENTS_WIDGET = "com.zhelearn.csustplanet.OPEN_CHAOXING_ASSIGNMENTS_WIDGET"
internal const val CHAOXING_WIDGET_TAG = "ChaoxingAssignmentsWidget"

private val updatedFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm")

private const val GLANCE_COLUMN_CHILD_LIMIT = 10
private val courseInfoWidth = 244.dp
private val panelVerticalPadding = 8.dp
private val refreshButtonSize = 28.dp
private val dividerPadding = 3.dp
private val dividerHeight = 1.dp
private val footerPadding = 3.dp

private enum class AssignmentRowLayout(val minHeight: Dp, val spacing: Dp) {
    Compact(17.dp, 2.dp),
    Inline(17.dp, 2.dp),
    Card(38.dp, 4.dp);

    fun rowsThatFit(height: Dp, fontScale: Float): Int =
        ((height + spacing) / (minHeight * fontScale + spacing)).toInt()
}

private data class WidgetLayout(val rowLayout: AssignmentRowLayout, val capacity: Int, val rowHeight: Dp)

private fun widgetLayout(size: DpSize, fontScale: Float): WidgetLayout {
    val compact = size.width < courseInfoWidth * fontScale
    val headerTextHeight = (if (compact) 20.dp else 28.dp) * fontScale
    val headerHeight = maxOf(refreshButtonSize, headerTextHeight)
    val footerHeight = if (compact) 14.dp * fontScale + footerPadding else 0.dp
    val bodyHeight = (size.height - panelVerticalPadding * 2 - headerHeight -
        dividerPadding * 2 - dividerHeight - footerHeight).coerceAtLeast(0.dp)

    val rowLayout = when {
        compact -> AssignmentRowLayout.Compact
        AssignmentRowLayout.Card.rowsThatFit(bodyHeight, fontScale) >= 3 -> AssignmentRowLayout.Card
        else -> AssignmentRowLayout.Inline
    }
    val capacity = rowLayout.rowsThatFit(bodyHeight, fontScale)
        .coerceIn(1, GLANCE_COLUMN_CHILD_LIMIT * GLANCE_COLUMN_CHILD_LIMIT)
    val rowHeight = (bodyHeight + rowLayout.spacing) / capacity - rowLayout.spacing
    return WidgetLayout(rowLayout, capacity, rowHeight)
}

internal object ChaoxingAssignmentsWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*>? = null
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as CSUSTPlanetApplication
        val assignments = app.chaoxingAssignmentsRepository.cachedAssignments.catch { error ->
            Log.w(CHAOXING_WIDGET_TAG, "Could not read assignments", error)
            emit(null)
        }
        val initial = assignments.first()
        provideContent {
            val snapshot by assignments.collectAsState(initial = initial)
            GlanceTheme {
                val fontScale = context.resources.configuration.fontScale.coerceAtLeast(1f)
                val layout = widgetLayout(LocalSize.current, fontScale)
                ChaoxingAssignmentsContent(context, snapshot, layout)
            }
        }
    }
}

class ChaoxingAssignmentsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ChaoxingAssignmentsWidget
}

private data class WidgetAssignment(val title: String, val courseName: String, val deadline: Instant)

@Composable
private fun ChaoxingAssignmentsContent(
    context: Context,
    snapshot: Cached<List<ChaoxingAssignment>>?,
    layout: WidgetLayout,
) {
    val compact = layout.rowLayout == AssignmentRowLayout.Compact
    val colors = GlanceTheme.colors
    val openApp = actionStartActivity(
        Intent(context, MainActivity::class.java)
            .setAction(OPEN_CHAOXING_ASSIGNMENTS_WIDGET)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )
    val panel = GlanceModifier.fillMaxSize().background(colors.widgetBackground).appWidgetBackground()
        .cornerRadius(24.dp)
        .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = panelVerticalPadding)

    if (snapshot == null) {
        Box(panel, contentAlignment = Alignment.TopEnd) {
            Box(GlanceModifier.fillMaxSize().clickable(openApp), contentAlignment = Alignment.Center) {
                AssignmentsEmptyState(context, hasCache = false)
            }
            RefreshButton(context)
        }
        return
    }

    val now = Instant.now()
    val items = snapshot.value.actionableAssignmentsSortedByDeadline().mapNotNull { assignment ->
        val deadline = assignment.deadline?.takeIf { it >= now } ?: return@mapNotNull null
        WidgetAssignment(assignment.title, assignment.courseName, deadline)
    }
    val showOverflowRow = compact && layout.capacity > 1 && items.size > layout.capacity
    val visible = items.take(if (showOverflowRow) layout.capacity - 1 else layout.capacity)
    val remaining = items.size - visible.size
    val updated = updatedFormat.format(Instant.ofEpochMilli(snapshot.cachedAt).atZone(ZoneId.systemDefault()))
    val updatedLabel = context.getString(R.string.widget_updated_at, updated)
    Column(panel) {
        AssignmentsHeader(context, items.size, updatedLabel, compact, remaining, openApp)
        Box(GlanceModifier.fillMaxWidth().clickable(openApp).padding(vertical = dividerPadding)) {
            Box(GlanceModifier.fillMaxWidth().height(dividerHeight).background(colors.outline)) {}
        }
        val body = GlanceModifier.fillMaxWidth().defaultWeight().clickable(openApp)
        if (items.isEmpty()) {
            Box(body, contentAlignment = Alignment.Center) {
                AssignmentsEmptyState(context, hasCache = true)
            }
        } else {
            AssignmentsRows(context, visible, if (showOverflowRow) remaining else 0, layout, now, body)
        }
        if (compact) {
            Text(
                updatedLabel,
                modifier = GlanceModifier.fillMaxWidth().clickable(openApp).padding(top = footerPadding),
                style = TextStyle(color = colors.onSurfaceVariant, fontSize = 10.sp, textAlign = TextAlign.Center),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AssignmentsRows(
    context: Context,
    items: List<WidgetAssignment>,
    overflowCount: Int,
    layout: WidgetLayout,
    now: Instant,
    modifier: GlanceModifier,
) {
    val rowCount = items.size + if (overflowCount > 0) 1 else 0
    Column(modifier) {
        // Each Glance Column supports at most ten direct children.
        for (rows in (0 until rowCount).chunked(GLANCE_COLUMN_CHILD_LIMIT)) {
            Column(GlanceModifier.fillMaxWidth()) {
                for (index in rows) {
                    val spacing = if (index == 0) 0.dp else layout.rowLayout.spacing
                    val slot = GlanceModifier.fillMaxWidth().height(layout.rowHeight + spacing).padding(top = spacing)
                    if (index < items.size) {
                        AssignmentRow(context, items[index], layout.rowLayout, now, slot)
                    } else {
                        Box(slot, contentAlignment = Alignment.Center) {
                            Text(
                                context.getString(R.string.chaoxing_widget_overflow_row, overflowCount),
                                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssignmentsHeader(
    context: Context,
    count: Int,
    updatedLabel: String,
    compact: Boolean,
    remaining: Int,
    openApp: Action,
) {
    val colors = GlanceTheme.colors
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            GlanceModifier.defaultWeight().clickable(openApp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                context.getString(R.string.feature_chaoxing_assignments),
                style = TextStyle(color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            Text(
                context.getString(R.string.chaoxing_widget_count, count),
                modifier = GlanceModifier.padding(start = 3.dp),
                style = TextStyle(
                    color = urgentColors.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                ),
                maxLines = 1,
            )
            if (!compact) {
                val style = TextStyle(color = colors.onSurfaceVariant, fontSize = 10.sp)
                Row(
                    GlanceModifier.defaultWeight().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(updatedLabel, style = style, maxLines = 1)
                    if (remaining > 0) {
                        Text(
                            context.getString(R.string.chaoxing_widget_overflow_header, remaining),
                            modifier = GlanceModifier.defaultWeight().padding(start = 4.dp),
                            style = style.copy(textAlign = TextAlign.End),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        RefreshButton(context)
    }
}

@Composable
private fun RefreshButton(context: Context) {
    val colors = GlanceTheme.colors
    Box(
        GlanceModifier.size(refreshButtonSize).background(colors.primaryContainer).cornerRadius(10.dp)
            .clickable(actionRunCallback<RefreshChaoxingAssignmentsAction>()),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            ImageProvider(R.drawable.widget_refresh),
            contentDescription = context.getString(R.string.chaoxing_assignments_refresh),
            modifier = GlanceModifier.size(18.dp),
            colorFilter = ColorFilter.tint(colors.onPrimaryContainer),
        )
    }
}

@Composable
private fun AssignmentsEmptyState(context: Context, hasCache: Boolean) {
    val colors = GlanceTheme.colors
    val message = if (hasCache) R.string.chaoxing_widget_no_active_assignments else R.string.chaoxing_widget_empty
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            context.getString(message),
            style = TextStyle(color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        if (!hasCache) {
            Text(
                context.getString(R.string.chaoxing_widget_empty_hint),
                modifier = GlanceModifier.padding(top = 3.dp),
                style = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp, textAlign = TextAlign.Center),
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun AssignmentRow(
    context: Context,
    item: WidgetAssignment,
    layout: AssignmentRowLayout,
    now: Instant,
    modifier: GlanceModifier,
) {
    val style = RelativeDateStyle.assignment(item.deadline.toEpochMilli() - now.toEpochMilli(), isCompleted = false)
    val palette = when (style) {
        RelativeDateStyle.Secondary, RelativeDateStyle.Overdue, RelativeDateStyle.Today -> urgentColors
        RelativeDateStyle.Tomorrow -> orangeColors
        RelativeDateStyle.DayAfterTomorrow -> greenColors
        RelativeDateStyle.Upcoming -> blueColors
    }
    val locale = context.resources.configuration.locales[0] ?: Locale.ROOT
    val relativeDeadline = relativeDateText(item.deadline, now, locale)
    val colors = GlanceTheme.colors
    if (layout == AssignmentRowLayout.Card) {
        val date = DateUtils.formatDateTime(
            context,
            item.deadline.toEpochMilli(),
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_YEAR or
                DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
        )
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.fillMaxHeight().width(4.dp).background(palette.accent).cornerRadius(2.dp)) {}
            Spacer(GlanceModifier.width(2.dp))
            Row(
                GlanceModifier.fillMaxHeight().defaultWeight().background(palette.card).cornerRadius(4.dp)
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(GlanceModifier.defaultWeight().padding(end = 4.dp)) {
                    Text(
                        item.title,
                        style = TextStyle(color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                    Text(
                        item.courseName,
                        style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp),
                        maxLines = 1,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    DeadlineBadge(relativeDeadline, palette)
                    Text(date, style = TextStyle(color = colors.onSurface, fontSize = 11.sp), maxLines = 1)
                }
            }
        }
    } else {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Text(
                item.title,
                modifier = GlanceModifier.defaultWeight().padding(end = 3.dp),
                style = TextStyle(color = colors.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
            )
            if (layout == AssignmentRowLayout.Inline) {
                Text(
                    item.courseName,
                    modifier = GlanceModifier.defaultWeight().padding(end = 4.dp),
                    style = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp),
                    maxLines = 1,
                )
            }
            DeadlineBadge(relativeDeadline, palette)
        }
    }
}

@Composable
private fun DeadlineBadge(text: String, colors: DeadlineColors) {
    Text(
        text,
        modifier = GlanceModifier.background(colors.badge).cornerRadius(12.dp)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        style = TextStyle(color = colors.onBadge, fontSize = 10.sp, fontWeight = FontWeight.Bold),
        maxLines = 1,
    )
}

private data class DeadlineColors(
    val accent: GlanceColorProvider,
    val card: GlanceColorProvider,
    val badge: GlanceColorProvider,
    val onBadge: GlanceColorProvider,
)

private fun deadlineColors(light: Color, dark: Color, solidBadge: Boolean = false): DeadlineColors {
    val accent = ColorProvider(light, dark)
    return DeadlineColors(
        accent = accent,
        card = ColorProvider(light.copy(alpha = 0.10f), dark.copy(alpha = 0.10f)),
        badge = if (solidBadge) accent else ColorProvider(light.copy(alpha = 0.14f), dark.copy(alpha = 0.14f)),
        onBadge = if (solidBadge) ColorProvider(Color.White, Color.Black) else accent,
    )
}

private val urgentColors = deadlineColors(Color(0xFFB3261E), Color(0xFFFFB4AB), solidBadge = true)
private val orangeColors = deadlineColors(Color(0xFF9C4A00), Color(0xFFFFB77C), solidBadge = true)
private val greenColors = deadlineColors(Color(0xFF2B6A3D), Color(0xFFA0D6AB))
private val blueColors = deadlineColors(Color(0xFF2359A6), Color(0xFFBCD8FF))
