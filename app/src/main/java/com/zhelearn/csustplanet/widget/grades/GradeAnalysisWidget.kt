package com.zhelearn.csustplanet.widget.grades

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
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
import androidx.glance.layout.RowScope
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import com.zhelearn.csustkit.GradeStatistics
import com.zhelearn.csustkit.gradeStatistics
import com.zhelearn.csustplanet.CSUSTPlanetApplication
import com.zhelearn.csustplanet.MainActivity
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.cache.Cached
import com.zhelearn.csustplanet.data.grades.toRustGrades
import com.zhelearn.csustplanet.ui.features.grades.gradeColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

internal const val OPEN_GRADE_ANALYSIS_WIDGET = "com.zhelearn.csustplanet.OPEN_GRADE_ANALYSIS_WIDGET"
private val updatedFormat = DateTimeFormatter.ofPattern("MM-dd HH:mm")

internal object GradeAnalysisWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*>? = null

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as CSUSTPlanetApplication
        val statistics = app.gradeRepository.cachedGrades.map { cached ->
            cached?.takeIf { it.value.isNotEmpty() }?.let {
                Cached(gradeStatistics(it.value.toRustGrades()), it.cachedAt)
            }
        }.flowOn(Dispatchers.Default).catch { error ->
            Log.w("GradeAnalysisWidget", "Could not read grade statistics", error)
            emit(null)
        }
        val initial = statistics.first()
        provideContent {
            val snapshot by statistics.collectAsState(initial = initial)
            GlanceTheme {
                GradeAnalysisContent(context, snapshot)
            }
        }
    }
}

class GradeAnalysisWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GradeAnalysisWidget
}

@Composable
private fun GradeAnalysisContent(context: Context, snapshot: Cached<GradeStatistics>?) {
    val colors = GlanceTheme.colors
    val openApp = actionStartActivity(
        Intent(context, MainActivity::class.java)
            .setAction(OPEN_GRADE_ANALYSIS_WIDGET)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )
    Column(
        modifier = GlanceModifier.fillMaxSize().background(colors.widgetBackground)
            .appWidgetBackground().cornerRadius(24.dp).padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = context.getString(R.string.feature_grade_analysis),
                modifier = GlanceModifier.defaultWeight().clickable(openApp),
                style = TextStyle(color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            Box(
                modifier = GlanceModifier.size(32.dp).background(colors.primaryContainer).cornerRadius(11.dp)
                    .clickable(actionRunCallback<RefreshGradeAnalysisAction>()),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.widget_refresh),
                    contentDescription = context.getString(R.string.grades_analysis_refresh),
                    modifier = GlanceModifier.size(18.dp),
                    colorFilter = ColorFilter.tint(colors.onPrimaryContainer),
                )
            }
        }
        if (snapshot == null) {
            Box(GlanceModifier.fillMaxWidth().defaultWeight().clickable(openApp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = context.getString(R.string.grades_empty),
                        style = TextStyle(color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = context.getString(R.string.grade_widget_empty_hint),
                        style = TextStyle(color = colors.onSurfaceVariant, fontSize = 10.sp, textAlign = TextAlign.Center),
                    )
                }
            }
        } else {
            GradeMetrics(context, snapshot.value, GlanceModifier.fillMaxWidth().defaultWeight().clickable(openApp))
            val updated = updatedFormat.format(Instant.ofEpochMilli(snapshot.cachedAt).atZone(ZoneId.systemDefault()))
            Text(
                text = context.getString(R.string.widget_updated_at, updated),
                modifier = GlanceModifier.fillMaxWidth().clickable(openApp),
                style = TextStyle(color = colors.onSurfaceVariant, fontSize = 10.sp, textAlign = TextAlign.Center),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun GradeMetrics(context: Context, statistics: GradeStatistics, modifier: GlanceModifier) {
    val decimalValue = R.string.grades_statistics_decimal_value
    val light = gradeColors(darkTheme = false)
    val dark = gradeColors(darkTheme = true)
    Column(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
            GradeMetric(
                context,
                R.string.grades_statistics_gpa,
                context.getString(decimalValue, statistics.gpa),
                ColorProvider(light.point(statistics.gpa), dark.point(statistics.gpa)),
            )
            GradeMetric(
                context,
                R.string.grades_analysis_total_credits,
                context.getString(R.string.grades_one_decimal_value, statistics.totalCredits),
                ColorProvider(light.credits, dark.credits),
            )
            GradeMetric(
                context,
                R.string.grade_widget_course_count,
                statistics.totalCourses.toString(),
                ColorProvider(light.courseCount, dark.courseCount),
            )
        }
        Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
            GradeMetric(
                context,
                R.string.grades_statistics_average,
                context.getString(decimalValue, statistics.averageGrade),
                ColorProvider(light.score(statistics.averageGrade), dark.score(statistics.averageGrade)),
            )
            GradeMetric(
                context,
                R.string.grade_widget_weighted_average,
                context.getString(decimalValue, statistics.weightedAverageGrade),
                ColorProvider(light.score(statistics.weightedAverageGrade), dark.score(statistics.weightedAverageGrade)),
            )
        }
    }
}

@Composable
private fun RowScope.GradeMetric(
    context: Context,
    @StringRes label: Int,
    value: String,
    color: GlanceColorProvider,
) {
    Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = context.getString(label),
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp, textAlign = TextAlign.Center),
            maxLines = 1,
        )
        Text(
            text = value,
            style = TextStyle(color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            maxLines = 1,
        )
    }
}
