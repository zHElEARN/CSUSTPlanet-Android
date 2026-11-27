package com.zhelearn.csustplanet.ui.features.overview

import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.PorterDuff
import android.graphics.Shader.TileMode
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.zhelearn.csustkit.SemesterSummary
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.LastUpdatedText
import com.zhelearn.csustplanet.ui.features.grades.gradeColors

@Composable
internal fun GradeOverviewCard(state: GradeOverviewState, isHidden: Boolean, toggleEnabled: Boolean, onToggle: () -> Unit, onOpen: () -> Unit, onRefresh: () -> Unit) {
    val colors = gradeColors()
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.feature_grades), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    OverviewHiddenToggle(isHidden, toggleEnabled, onToggle)
                }
                state.cachedAt?.let { LastUpdatedText(it, modifier = Modifier.padding(start = 8.dp)) }
                IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                    if (state.isLoading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.grades_refresh))
                }
            }
            Row(Modifier.fillMaxWidth().padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f).heightIn(min = 80.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom)) {
                    val statistics = state.statistics
                    Text(if (isHidden || statistics == null) stringResource(R.string.overview_grade_placeholder) else stringResource(R.string.grades_statistics_decimal_value, statistics.gpa),
                        fontSize = 32.sp, fontWeight = FontWeight.Bold,
                        color = if (isHidden || statistics == null) MaterialTheme.colorScheme.onSurfaceVariant else colors.point(statistics.gpa))
                    Text(if (isHidden) stringResource(R.string.overview_grade_hidden) else if (statistics == null) stringResource(R.string.overview_grade_empty) else stringResource(R.string.overview_grade_average, statistics.averageGrade),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val semesters = if (isHidden) null else state.statistics?.semesters?.takeIf { it.isNotEmpty() }
                if (semesters != null) {
                    GradeOverviewChart(semesters, semesters.map { colors.point(it.gpa) }, Modifier.weight(1f).height(80.dp))
                } else Box(Modifier.weight(1f).height(80.dp))
            }
        }
    }
}

@Composable
private fun GradeOverviewChart(semesters: List<SemesterSummary>, colors: List<Color>, modifier: Modifier = Modifier) {
    val description = semesters.map { stringResource(R.string.overview_grade_chart_item, it.semester, it.gpa) }.joinToString("；")
    val chartDescription = stringResource(R.string.overview_grade_chart_description, description)
    val model = remember(semesters) {
        CartesianChartModel(LineCartesianLayerModel.build { series(y = semesters.map { it.gpa }) })
    }
    val pointStyles = colors.map { LineCartesianLayer.Point(rememberShapeComponent(Fill(it), CircleShape), size = 7.dp) }
    val pointProvider = remember(pointStyles) {
        object : LineCartesianLayer.PointProvider {
            override fun getPoint(entry: LineCartesianLayerModel.Entry, extraStore: ExtraStore) = pointStyles[entry.x.toInt()]
            override fun getLargestPoint(extraStore: ExtraStore) = pointStyles.first()
        }
    }
    val lineFill = remember(semesters, colors) {
        val stops = semesters.indices.distinctBy { semesters[it].gpa }
        if (stops.size == 1) {
            LineCartesianLayer.LineFill.single(Fill(colors[stops.single()]))
        } else {
            LineCartesianLayer.LineFill.colorScale { stops.forEach { colors[it] at semesters[it].gpa } }
        }
    }
    val areaFill = remember(colors) { LineCartesianLayer.AreaFill.single(Fill(GradeAreaBrush(colors))) }
    val line = remember(lineFill, areaFill, pointProvider) {
        LineCartesianLayer.Line(fill = lineFill, areaFill = areaFill, pointProvider = pointProvider)
    }
    // Give the single data point an x range so Vico can place it at the center.
    val range = remember(semesters.size) {
        if (semesters.size == 1) CartesianLayerRangeProvider.fixed(minX = -0.5, maxX = 0.5)
        else CartesianLayerRangeProvider.fixed()
    }
    ProvideVicoTheme(rememberM3VicoTheme()) {
        val layer = rememberLineCartesianLayer(
            lineProvider = LineCartesianLayer.LineProvider.series(line),
            rangeProvider = range,
        )
        CartesianChartHost(
            chart = rememberCartesianChart(layer),
            model = model,
            modifier = modifier.semantics { contentDescription = chartDescription },
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content, minZoom = Zoom.Content),
        )
    }
}

private class GradeAreaBrush(private val colors: List<Color>) : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val values = if (colors.size == 1) listOf(colors.first(), colors.first()) else colors
        // Combining two linear gradients requires hardware support available from API 28.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return LinearGradient(0f, 0f, size.width.coerceAtLeast(1f), 0f,
                values.map { it.copy(alpha = 0.14f).toArgb() }.toIntArray(), null, TileMode.CLAMP)
        }
        val horizontal = LinearGradient(0f, 0f, size.width.coerceAtLeast(1f), 0f,
            values.map(Color::toArgb).toIntArray(), null, TileMode.CLAMP)
        val fade = LinearGradient(0f, 0f, 0f, size.height.coerceAtLeast(1f),
            0x38ffffff, 0x0affffff, TileMode.CLAMP)
        return ComposeShader(horizontal, fade, PorterDuff.Mode.DST_IN)
    }
}
