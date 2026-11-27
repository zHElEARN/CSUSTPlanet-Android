package com.zhelearn.csustplanet.ui.features.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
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
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.zhelearn.csustkit.ElectricityRecord
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.ui.components.LastUpdatedText
import com.zhelearn.csustplanet.ui.components.relativeDateText
import com.zhelearn.csustplanet.ui.features.electricity.powerColor
import java.time.Instant
import java.util.Locale

@Composable
internal fun DormOverviewCard(state: DormOverviewState, isHidden: Boolean, toggleEnabled: Boolean, onToggle: () -> Unit, onOpen: () -> Unit, onRefresh: () -> Unit) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.overview_dorm_title), modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (state.dorm != null) OverviewHiddenToggle(isHidden, toggleEnabled, onToggle)
                }
                if (state.dorm != null) {
                    state.dorm.updatedAt?.let { LastUpdatedText(it, modifier = Modifier.padding(start = 8.dp)) }
                    IconButton(onClick = onRefresh, enabled = !state.querying) {
                        if (state.querying) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.overview_dorm_refresh))
                    }
                }
            }
            if (state.loading) {
                Box(Modifier.fillMaxWidth().height(88.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f).heightIn(min = 88.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (state.dorm != null && isHidden) stringResource(R.string.overview_dorm_hidden)
                            else state.dorm?.room ?: stringResource(R.string.overview_dorm_unbound),
                            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.weight(1f))
                        val electricity = state.dorm?.electricity
                        if (state.dorm != null && isHidden) {
                            Row {
                                Text(stringResource(R.string.overview_grade_placeholder),
                                    modifier = Modifier.alignByBaseline(), style = MaterialTheme.typography.headlineMedium,
                                    fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(stringResource(R.string.overview_dorm_unit), modifier = Modifier.padding(start = 4.dp).alignByBaseline(),
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(stringResource(R.string.overview_electricity_hidden), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (electricity == null) {
                            Text(stringResource(R.string.overview_dorm_add), style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(R.string.overview_dorm_view), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary)
                        } else {
                            Row {
                                Text(stringResource(R.string.grades_statistics_decimal_value, electricity),
                                    modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
                                    style = MaterialTheme.typography.headlineMedium, fontSize = 32.sp, fontWeight = FontWeight.Bold,
                                    color = powerColor(electricity), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(stringResource(R.string.overview_dorm_unit), modifier = Modifier.padding(start = 4.dp).alignByBaseline(),
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val now = Instant.now()
                            state.exhaustionDate?.takeIf { it.isAfter(now) }?.let { date ->
                                val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
                                Text(stringResource(R.string.overview_dorm_exhaustion, relativeDateText(date, now, locale)),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (!isHidden && state.chartRecords.isNotEmpty()) {
                        DormOverviewChart(state.chartRecords, state.chartMinimum, state.chartMaximum,
                            Modifier.weight(1f).height(88.dp).padding(vertical = 4.dp))
                    } else {
                        Box(Modifier.weight(1f).height(88.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DormOverviewChart(records: List<ElectricityRecord>, minimum: Double, maximum: Double, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.overview_dorm_chart_description, records.first().electricity, records.last().electricity)
    val blue = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF80B9FF) else Color(0xFF176AC0)
    val timestamps = remember(records) {
        val first = records.first().date.toEpochMilli()
        records.map { it.date.toEpochMilli() - first }
    }
    val model = remember(records, timestamps) {
        CartesianChartModel(LineCartesianLayerModel.build { series(x = timestamps, y = records.map { it.electricity }) })
    }
    val range = remember(timestamps, minimum, maximum) {
        if (timestamps.first() == timestamps.last()) {
            CartesianLayerRangeProvider.fixed(minX = -1.0, maxX = 1.0, minY = minimum, maxY = maximum)
        } else {
            CartesianLayerRangeProvider.fixed(minY = minimum, maxY = maximum)
        }
    }
    val point = if (records.size < 3) {
        LineCartesianLayer.Point(rememberShapeComponent(Fill(blue), CircleShape), size = 6.dp)
    } else null
    val line = remember(blue, point, minimum) {
        LineCartesianLayer.Line(
            fill = LineCartesianLayer.LineFill.single(Fill(blue)),
            stroke = LineCartesianLayer.LineStroke.Continuous(thickness = 2.5.dp, cap = StrokeCap.Round),
            areaFill = LineCartesianLayer.AreaFill.single(
                Fill(Brush.verticalGradient(listOf(blue.copy(alpha = 0.2f), blue.copy(alpha = 0.04f)))),
                splitY = { minimum },
            ),
            pointProvider = point?.let { LineCartesianLayer.PointProvider.single(it) },
        )
    }
    ProvideVicoTheme(rememberM3VicoTheme()) {
        val layer = rememberLineCartesianLayer(
            lineProvider = LineCartesianLayer.LineProvider.series(line),
            rangeProvider = range,
        )
        CartesianChartHost(
            chart = rememberCartesianChart(layer),
            model = model,
            modifier = modifier.semantics { contentDescription = description },
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content, minZoom = Zoom.Content),
        )
    }
}
